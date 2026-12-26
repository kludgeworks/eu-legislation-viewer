// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import com.sun.source.tree.ClassTree;
import com.sun.source.util.DocTrees;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePathScanner;
import io.cucumber.messages.types.Comment;
import io.cucumber.messages.types.GherkinDocument;
import io.cucumber.messages.types.RuleChild;
import io.cucumber.messages.types.Scenario;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.tools.ToolProvider;
import org.jspecify.annotations.Nullable;

/**
 * Reads the Javadoc of the rule records from their sources, with the parser of the JDK, and checks
 * each {@code {@snippet}} in it. Class files have no Javadoc.
 *
 * <p>A snippet shows the statement of a rule from its feature: {@code {@snippet lang="properties"
 * file="catalogue/search.feature" region="a-year-of-two-digits"}}. The feature marks the region
 * with the comments {@code # @start region="..."} and {@code # @end}. The {@code javadoc} tool
 * reads these marks only with {@code lang="properties"}.
 */
public final class RuleDocs {
  private static final Pattern SNIPPET = Pattern.compile("\\{@snippet\\b([^}]*)}");

  private static final Pattern ATTRIBUTE = Pattern.compile("(\\w+)\\s*=\\s*\"([^\"]*)\"");

  private RuleDocs() {}

  /**
   * Returns the Javadoc of each class in the sources of {@code applied}, by binary name, as one
   * line. {@code root} is the root of the sources.
   */
  public static Map<String, String> read(Path root, Collection<RulesApplied.Applied> applied)
      throws IOException {
    var paths =
        applied.stream().map(RulesApplied.Applied::source).distinct().map(root::resolve).toList();
    var docs = new LinkedHashMap<String, String>();
    var compiler = Objects.requireNonNull(ToolProvider.getSystemJavaCompiler(), "no javac");
    try (var files = compiler.getStandardFileManager(null, Locale.ROOT, StandardCharsets.UTF_8)) {
      var task =
          (JavacTask)
              compiler.getTask(
                  null,
                  files,
                  null,
                  List.of("-proc:none"),
                  null,
                  files.getJavaFileObjectsFromPaths(paths));
      var trees = DocTrees.instance(task);
      for (var unit : task.parse()) {
        new TreePathScanner<Void, String>() {
          @Override
          public Void visitClass(ClassTree tree, String outer) {
            var name = outer + tree.getSimpleName();
            var doc = trees.getDocCommentTree(getCurrentPath());
            if (doc != null) {
              docs.put(
                  name,
                  doc.getFullBody().stream()
                      .map(Object::toString)
                      .collect(Collectors.joining())
                      .replaceAll("\\s+", " ")
                      .strip());
            }
            return super.visitClass(tree, name + "$");
          }
        }.scan(unit, unit.getPackageName() + ".");
      }
    }
    return docs;
  }

  /**
   * Checks each {@code {@snippet}} in the Javadoc of a rule record. The file is {@code <module
   * folder>/<feature>.feature} of the feature that has the rule. The file has the region. The
   * region is the name of the rule. The region mark is below the {@code Rule:} line of that name
   * and above its first example. So a rule has its snippet in the Javadoc of its record, and in no
   * other place. Each record of a rule of a feature has a snippet. A metarule has no snippet,
   * because the feature has no {@code Rule:} of its name. Returns one line for each fault.
   *
   * @param features the snippet path: the folder of the module folders of the features
   * @param documents the features in {@code features}
   * @param docs the Javadoc of the records, from {@link #read}
   */
  public static List<String> snippets(
      Path features,
      List<GherkinDocument> documents,
      List<RulesApplied.Applied> applied,
      Map<String, String> docs)
      throws IOException {
    var files = new HashMap<String, String>();
    var byGroup = new HashMap<String, GherkinDocument>();
    for (var document : documents) {
      // The parser gives the file as a URI: file:/.../catalogue/search.feature.
      var uri = document.getUri().orElse("");
      files.put(uri, features.relativize(Path.of(URI.create(uri))).toString());
      byGroup.put(RulesApplied.group(document), document);
    }
    var rules = RulesWiki.rules(documents);
    var problems = new ArrayList<String>();
    for (var each : RulesApplied.grouped(applied, documents)) {
      var document = Optional.ofNullable(byGroup.get(each.group()));
      var expected = document.map(d -> files.get(d.getUri().orElse(""))).orElse("");
      var matcher = SNIPPET.matcher(docs.getOrDefault(each.type(), ""));
      // A metarule has no Rule: line, so it has no statement to show.
      if (document.isPresent() && !RulesApplied.isFeatureRule(each) && !matcher.find()) {
        problems.add(
            each.shown()
                + ": the record of "
                + each.name()
                + " has no snippet: add {@snippet lang=\"properties\" file=\""
                + expected
                + "\" region=\""
                + each.name()
                + "\"} to its Javadoc");
      }
      matcher.reset();
      while (matcher.find()) {
        var attributes =
            ATTRIBUTE
                .matcher(matcher.group(1))
                .results()
                .collect(Collectors.toMap(m -> m.group(1), m -> m.group(2), (a, b) -> b));
        var file = attributes.getOrDefault("file", "");
        var region = attributes.getOrDefault("region", "");
        var shown = each.shown();
        var mark = "# @start region=\"" + region + "\"";
        var path = features.resolve(file);
        if (!file.equals(expected)) {
          problems.add(
              shown
                  + ": the snippet file "
                  + file
                  + " is not "
                  + expected
                  + ", the feature of "
                  + each.name());
        } else if (!Files.isRegularFile(path) || !Files.readString(path).contains(mark)) {
          problems.add(shown + ": the region " + region + " is not in " + file);
        } else if (!region.equals(each.name())) {
          problems.add(
              shown + ": the snippet region " + region + " is not the rule name " + each.name());
        } else if (document.isPresent()
            && !belowItsRule(document.orElseThrow(), rules.get(each.rule()), mark)) {
          problems.add(
              shown
                  + ": the region mark "
                  + region
                  + " in "
                  + file
                  + " is not below the Rule line of "
                  + region
                  + " and above its first Example");
        }
      }
    }
    return problems;
  }

  /** Returns whether a mark is between the title of its rule and the first example of that rule. */
  private static boolean belowItsRule(
      GherkinDocument document, RulesWiki.@Nullable Text text, String mark) {
    if (text == null) {
      return false;
    }
    var rule = text.rule();
    long top = rule.getLocation().getLine();
    long bottom =
        rule.getChildren().stream()
            .map(RuleChild::getScenario)
            .flatMap(Optional::stream)
            .map(Scenario::getLocation)
            .mapToLong(location -> location.getLine())
            .min()
            .orElse(Long.MAX_VALUE);
    return document.getComments().stream()
        .filter(comment -> comment.getText().strip().equals(mark))
        .map(Comment::getLocation)
        .anyMatch(location -> location.getLine() > top && location.getLine() < bottom);
  }
}
