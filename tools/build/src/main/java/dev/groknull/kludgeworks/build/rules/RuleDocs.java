// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import com.sun.source.doctree.AttributeTree;
import com.sun.source.doctree.SnippetTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.util.DocTreeScanner;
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
import java.util.stream.Collectors;
import java.util.stream.LongStream;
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
  private static final String END = "# @end";
  private static final String LANG = "properties";

  private RuleDocs() {}

  /**
   * One {@code {@snippet}} of a Javadoc. A component is null when the snippet has no attribute of
   * that name.
   *
   * @param lang the value of its attribute {@code lang}
   * @param file the value of its attribute {@code file}
   * @param region the value of its attribute {@code region}
   */
  public record Snippet(@Nullable String lang, @Nullable String file, @Nullable String region) {}

  /**
   * Returns the snippets in the Javadoc of each class in the sources of {@code applied}, by binary
   * name. It reads the tree of the Javadoc, so a snippet in {@code {@code}} or in an HTML comment
   * is text and does not count. {@code root} is the root of the sources.
   */
  public static Map<String, List<Snippet>> read(Path root, Collection<RulesApplied.Applied> applied)
      throws IOException {
    var paths =
        applied.stream().map(RulesApplied.Applied::source).distinct().map(root::resolve).toList();
    var docs = new LinkedHashMap<String, List<Snippet>>();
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
              var snippets = new ArrayList<Snippet>();
              new DocTreeScanner<Void, Void>() {
                @Override
                public Void visitSnippet(SnippetTree snippet, Void unused) {
                  snippets.add(snippet(snippet));
                  return super.visitSnippet(snippet, unused);
                }
              }.scan(doc, null);
              docs.put(name, List.copyOf(snippets));
            }
            return super.visitClass(tree, name + "$");
          }
        }.scan(unit, unit.getPackageName() + ".");
      }
    }
    return docs;
  }

  /** Returns the attributes {@code lang}, {@code file} and {@code region} of a snippet. */
  private static Snippet snippet(SnippetTree tree) {
    var values = new HashMap<String, String>();
    for (var each : tree.getAttributes()) {
      if (each instanceof AttributeTree attribute) {
        values.put(
            attribute.getName().toString(),
            attribute.getValue() == null
                ? ""
                : attribute.getValue().stream()
                    .map(Object::toString)
                    .collect(Collectors.joining()));
      }
    }
    return new Snippet(values.get("lang"), values.get("file"), values.get("region"));
  }

  /**
   * Checks each {@code {@snippet}} in the Javadoc of a rule record. Each record of a rule of a
   * feature has one snippet, with the attributes {@code lang}, {@code file} and {@code region}. The
   * lang is {@code properties}. The file is {@code <module folder>/<feature>.feature} of the
   * feature that has the rule. A comment line of the file is the region mark. The region is the
   * name of the rule. The region mark is below the {@code Rule:} line of that name and above its
   * first example, and one {@code # @end} is between the mark and that example. The tool reads only
   * the Javadoc of rule records. A metarule has no snippet, because the feature has no {@code
   * Rule:} of its name. Returns one line for each fault.
   *
   * @param features the snippet path: the folder of the module folders of the features
   * @param documents the features in {@code features}
   * @param applied the rule records, with the rule or the feature that each applies
   * @param docs the Javadoc of the records, from {@link #read}
   */
  public static List<String> snippets(
      Path features,
      List<GherkinDocument> documents,
      List<RulesApplied.Applied> applied,
      Map<String, List<Snippet>> docs) {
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
      var snippets = docs.getOrDefault(each.type(), List.of());
      var shown = each.shown();
      if (document.isEmpty()) {
        continue;
      }
      if (RulesApplied.isMetarule(each)) {
        // A metarule has no Rule: line, so it has no statement to show.
        if (!snippets.isEmpty()) {
          problems.add(shown + " is a metarule: a metarule has no snippet");
        }
        continue;
      }
      if (snippets.size() != 1) {
        problems.add(
            snippets.isEmpty()
                ? shown
                    + ": the record of "
                    + each.name()
                    + " has no snippet: add {@snippet lang=\""
                    + LANG
                    + "\" file=\""
                    + expected
                    + "\" region=\""
                    + each.name()
                    + "\"} to its Javadoc"
                : shown
                    + ": the record of "
                    + each.name()
                    + " has "
                    + snippets.size()
                    + " snippets: a rule record has one");
        continue;
      }
      check(snippets.getFirst(), each, document.orElseThrow(), expected, rules)
          .ifPresent(problems::add);
    }
    return problems;
  }

  /** Returns the first fault of the one snippet of a rule record, or empty if it has none. */
  private static Optional<String> check(
      Snippet snippet,
      RulesApplied.Applied each,
      GherkinDocument document,
      String expected,
      Map<String, RulesWiki.Text> rules) {
    var shown = each.shown();
    var lang = snippet.lang();
    var file = snippet.file();
    var region = snippet.region();
    if (lang == null || file == null || region == null) {
      var missing = lang == null ? "lang" : file == null ? "file" : "region";
      return Optional.of(shown + " has a snippet with no " + missing + " attribute");
    }
    if (!lang.equals(LANG)) {
      return Optional.of(shown + ": the snippet lang " + lang + " is not " + LANG);
    }
    if (!file.equals(expected)) {
      return Optional.of(
          shown
              + ": the snippet file "
              + file
              + " is not "
              + expected
              + ", the feature of "
              + each.name());
    }
    var mark = "# @start region=\"" + region + "\"";
    if (lines(document, mark).findAny().isEmpty()) {
      return Optional.of(shown + ": the region " + region + " is not in " + file);
    }
    if (!region.equals(each.name())) {
      return Optional.of(
          shown + ": the snippet region " + region + " is not the rule name " + each.name());
    }
    var text = rules.get(each.rule());
    if (!belowItsRule(text, document, mark)) {
      return Optional.of(
          shown
              + ": the region mark "
              + region
              + " in "
              + file
              + " is not below the Rule line of "
              + region
              + " and above its first Example");
    }
    if (!endsAboveTheExamples(text, document, mark)) {
      return Optional.of(
          shown
              + ": the region "
              + region
              + " in "
              + file
              + " does not have exactly one "
              + END
              + " below its mark and above the first Example of "
              + region);
    }
    return Optional.empty();
  }

  /** Returns whether a mark is between the title of its rule and the first example of that rule. */
  private static boolean belowItsRule(
      RulesWiki.@Nullable Text text, GherkinDocument document, String mark) {
    if (text == null) {
      return false;
    }
    long top = text.rule().getLocation().getLine();
    long bottom = firstExample(text);
    return lines(document, mark).anyMatch(line -> line > top && line < bottom);
  }

  /**
   * Returns whether exactly one {@code # @end} is between the mark below the title of its rule and
   * the first example of that rule.
   */
  private static boolean endsAboveTheExamples(
      RulesWiki.@Nullable Text text, GherkinDocument document, String mark) {
    if (text == null) {
      return false;
    }
    long top = text.rule().getLocation().getLine();
    long bottom = firstExample(text);
    var start =
        lines(document, mark)
            .filter(line -> line > top && line < bottom)
            .findFirst()
            .orElse(bottom);
    return lines(document, END).filter(line -> line > start && line < bottom).count() == 1;
  }

  /** Returns the line of the first example of a rule, or the largest line if it has none. */
  private static long firstExample(RulesWiki.Text text) {
    return text.rule().getChildren().stream()
        .map(RuleChild::getScenario)
        .flatMap(Optional::stream)
        .map(Scenario::getLocation)
        .mapToLong(location -> location.getLine())
        .min()
        .orElse(Long.MAX_VALUE);
  }

  /** Returns the lines of the comments of a feature that say {@code text}. */
  private static LongStream lines(GherkinDocument document, String text) {
    return document.getComments().stream()
        .filter(comment -> comment.getText().strip().equals(text))
        .map(Comment::getLocation)
        .mapToLong(location -> location.getLine());
  }
}
