// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import static java.util.function.Predicate.not;

import com.sun.source.doctree.AttributeTree;
import com.sun.source.doctree.DocCommentTree;
import com.sun.source.doctree.ParamTree;
import com.sun.source.doctree.SnippetTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.util.DocTreeScanner;
import com.sun.source.util.DocTrees;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreePathScanner;
import io.cucumber.messages.types.Comment;
import io.cucumber.messages.types.GherkinDocument;
import io.cucumber.messages.types.Location;
import io.cucumber.messages.types.RuleChild;
import io.cucumber.messages.types.Scenario;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import javax.tools.ToolProvider;
import org.jspecify.annotations.Nullable;

/**
 * Reads the Javadoc of the rule records from their sources, and checks it against the features. The
 * {@code javadoc} tool reads the region marks of a snippet only with {@code lang="properties"}.
 */
public final class RuleDocs {
  private static final String END = "# @end";
  private static final String LANG = "properties";
  private static final Pattern LINE_COMMENT = Pattern.compile("^\\s*//(.*)$");
  private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?])\\s+");

  /** The words that a {@code @param} can add to its name and still say only its name. */
  private static final Set<String> FILLERS =
      Stream.of(
              "the", "a", "an", "of", "it", "its", "this", "that", "to", "in", "on", "for", "and",
              "or", "is", "are", "by", "with", "act")
          .map(RuleDocs::stem)
          .collect(Collectors.toUnmodifiableSet());

  private RuleDocs() {}

  /**
   * One {@code {@snippet}} of a Javadoc. A component is null when the snippet has no attribute of
   * that name.
   */
  public record Snippet(@Nullable String lang, @Nullable String file, @Nullable String region) {}

  /**
   * The Javadoc of a class, and its runs of line comments outside its nested classes.
   *
   * @param above the sentences above the first snippet, or of the whole text if it has none
   */
  public record Doc(
      List<Snippet> snippets,
      List<String> above,
      Map<String, String> params,
      List<String> comments) {
    public Doc {
      snippets = List.copyOf(snippets);
      above = List.copyOf(above);
      params = Collections.unmodifiableMap(new LinkedHashMap<>(params));
      comments = List.copyOf(comments);
    }
  }

  /**
   * Returns the Javadoc of each class in the sources of {@code applied}, by binary name. A snippet
   * in {@code {@code}} or in an HTML comment is text and does not count. {@code root} is the root
   * of the sources.
   */
  public static Map<String, Doc> read(Path root, Collection<RulesApplied.Applied> applied)
      throws IOException {
    var paths =
        applied.stream().map(RulesApplied.Applied::source).distinct().map(root::resolve).toList();
    var docs = new LinkedHashMap<String, Doc>();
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
      var positions = trees.getSourcePositions();
      for (var unit : task.parse()) {
        var source = unit.getSourceFile().getCharContent(true).toString();
        new TreePathScanner<@Nullable Void, String>() {
          @Override
          public @Nullable Void visitClass(ClassTree tree, String outer) {
            var name = outer + tree.getSimpleName();
            var doc = trees.getDocCommentTree(getCurrentPath());
            if (doc != null) {
              docs.put(name, doc(doc, lineComments(source, unit, tree, positions)));
            }
            return super.visitClass(tree, name + "$");
          }
        }.scan(unit, unit.getPackageName() + ".");
      }
    }
    return docs;
  }

  private static Doc doc(DocCommentTree doc, List<String> comments) {
    var snippets = new ArrayList<Snippet>();
    new DocTreeScanner<@Nullable Void, @Nullable Void>() {
      @Override
      public @Nullable Void visitSnippet(SnippetTree snippet, @Nullable Void unused) {
        snippets.add(snippet(snippet));
        return super.visitSnippet(snippet, null);
      }
    }.scan(doc, null);
    var above = new StringBuilder();
    for (var each : doc.getFullBody()) {
      if (each instanceof SnippetTree) {
        break;
      }
      above.append(each);
    }
    var params = new LinkedHashMap<String, String>();
    for (var tag : doc.getBlockTags()) {
      if (tag instanceof ParamTree param) {
        params.put(
            param.getName().toString(),
            param.getDescription().stream().map(Object::toString).collect(Collectors.joining()));
      }
    }
    return new Doc(snippets, sentences(above.toString()), params, comments);
  }

  private record Span(long start, long end) {
    boolean has(long position) {
      return position >= start && position < end;
    }
  }

  private static List<String> lineComments(
      String source, CompilationUnitTree unit, ClassTree tree, SourcePositions positions) {
    var nested =
        tree.getMembers().stream()
            .filter(ClassTree.class::isInstance)
            .map(member ->
                new Span(
                    positions.getStartPosition(unit, member),
                    positions.getEndPosition(unit, member)))
            .toList();
    var start = (int) positions.getStartPosition(unit, tree);
    var end = (int) positions.getEndPosition(unit, tree);
    var runs = new ArrayList<String>();
    var run = new StringBuilder();
    var at = start;
    for (var line : source.substring(start, end).split("\n", -1)) {
      var offset = at;
      at += line.length() + 1;
      var matcher = LINE_COMMENT.matcher(line);
      if (matcher.matches() && nested.stream().noneMatch(span -> span.has(offset))) {
        run.append(' ').append(matcher.group(1).strip());
      } else if (!run.isEmpty()) {
        runs.add(run.toString().strip());
        run.setLength(0);
      }
    }
    if (!run.isEmpty()) {
      runs.add(run.toString().strip());
    }
    return runs;
  }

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
   * Returns one line for each fault in the snippets of the rule records. README.md, convention 6,
   * gives the form.
   *
   * @param features the folder of the module folders of the features
   */
  public static List<String> snippets(
      Path features,
      List<GherkinDocument> documents,
      List<RulesApplied.Applied> applied,
      Map<String, Doc> docs) {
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
      var doc = docs.get(each.type());
      var snippets = doc == null ? List.<Snippet>of() : doc.snippets();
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

  /** Returns one line for each fault in the comments of the rule records: see {@link #snippets}. */
  public static List<String> comments(
      Path features,
      List<GherkinDocument> documents,
      List<RulesApplied.Applied> applied,
      Map<String, Doc> docs)
      throws IOException {
    var problems = new ArrayList<String>();
    for (var each : RulesApplied.grouped(applied, documents)) {
      var doc = docs.get(each.type());
      if (doc == null || RulesApplied.isMetarule(each)) {
        continue;
      }
      var shown = each.shown();
      var statement = doc.snippets().size() == 1 ? region(features, doc.snippets().getFirst()) : "";
      if (doc.above().size() > 2) {
        var count = doc.above().size();
        problems.add(shown + ": the Javadoc has " + count + " sentences above the snippet");
      }
      for (var sentence : doc.above()) {
        if (says(statement, sentence)) {
          problems.add(shown + ": the Javadoc says the statement again: " + sentence);
        }
      }
      for (var param : doc.params().entrySet()) {
        if (onlyItsName(param.getKey(), param.getValue())) {
          problems.add(shown + ": @param " + param.getKey() + " says only its name");
        }
      }
      for (var comment : doc.comments()) {
        for (var sentence : sentences(comment)) {
          if (says(statement, sentence)) {
            problems.add(shown + ": a line comment says the statement again: " + sentence);
          }
        }
      }
    }
    return problems;
  }

  private static String region(Path features, Snippet snippet) throws IOException {
    var file = snippet.file();
    if (file == null || !Files.isRegularFile(features.resolve(file))) {
      return "";
    }
    var lines = Files.readAllLines(features.resolve(file)).stream().map(String::strip).toList();
    var at = lines.indexOf("# @start region=\"" + snippet.region() + "\"");
    var end = lines.subList(at + 1, lines.size()).indexOf(END);
    return at < 0
        ? ""
        : String.join(" ", lines.subList(at + 1, end < 0 ? lines.size() : at + 1 + end));
  }

  private static List<String> sentences(String text) {
    return Arrays.stream(SENTENCE_END.split(text.replaceAll("\\s+", " ").strip()))
        .map(String::strip)
        .filter(sentence -> sentence.chars().anyMatch(Character::isLetter))
        .toList();
  }

  private static boolean says(String statement, String sentence) {
    var words = normal(sentence);
    return words.split(" ", -1).length >= 4
        && (" " + normal(statement) + " ").contains(" " + words + " ");
  }

  private static boolean onlyItsName(String name, String text) {
    var own = words(String.join(" ", name.split("(?=\\p{Lu})", -1)));
    var said = words(text);
    said.removeAll(FILLERS);
    return own.containsAll(said);
  }

  private static Set<String> words(String text) {
    return Arrays.stream(normal(text).split(" ", -1))
        .filter(not(String::isEmpty))
        .map(RuleDocs::stem)
        .collect(Collectors.toCollection(HashSet::new));
  }

  private static String stem(String word) {
    return word.length() > 2 && word.endsWith("s") ? word.substring(0, word.length() - 1) : word;
  }

  private static String normal(String text) {
    return text.replaceAll("\\{@\\w+\\s*([^}]*)}", "$1")
        .replaceAll("<[^>]+>", " ")
        .toLowerCase(Locale.ROOT)
        .replaceAll("[^\\p{L}\\p{N}]+", " ")
        .strip();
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
    if (!LANG.equals(lang)) {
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
        .mapToLong(Location::getLine)
        .min()
        .orElse(Long.MAX_VALUE);
  }

  /** Returns the lines of the comments of a feature that say {@code text}. */
  private static LongStream lines(GherkinDocument document, String text) {
    return document.getComments().stream()
        .filter(comment -> comment.getText().strip().equals(text))
        .map(Comment::getLocation)
        .mapToLong(Location::getLine);
  }
}
