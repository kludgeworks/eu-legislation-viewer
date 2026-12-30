// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import com.github.difflib.DiffUtils;
import com.github.difflib.UnifiedDiffUtils;
import io.cucumber.gherkin.GherkinParser;
import io.cucumber.messages.ndjson.Json;
import io.cucumber.messages.types.DataTable;
import io.cucumber.messages.types.Envelope;
import io.cucumber.messages.types.Feature;
import io.cucumber.messages.types.GherkinDocument;
import io.cucumber.messages.types.Pickle;
import io.cucumber.messages.types.Rule;
import io.cucumber.messages.types.Scenario;
import io.cucumber.messages.types.Step;
import io.cucumber.messages.types.TableCell;
import io.cucumber.messages.types.TableRow;
import io.cucumber.messages.types.Tag;
import io.cucumber.messages.types.TestCase;
import io.cucumber.messages.types.TestCaseStarted;
import io.cucumber.messages.types.TestStepResultStatus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * Writes the business rules as wiki pages, one page for each feature, from the runs of the rules
 * suites (Cucumber's messages, {@link RulesMessages}).
 *
 * <p>Each page gives the rules of its feature, and each example with its result in the run. If the
 * features of the last release are given, each rule says whether it is new or changed since then,
 * and a changed rule shows the difference. A page that has no change says that it is as released.
 *
 * <p>It writes no page if a rule has no example, if an example is not in a rule, if a rule has no
 * name (such as tags-of-an-occurrence), or if two rules of a feature have the same name.
 *
 * <p>A page shows a rule's background, its examples' doc strings, and the tags of the rule and of
 * each example. The tag {@code @known-bug} marks an example that shows a filed bug. With the tag of
 * the issue's number, the page links to the issue.
 *
 * <p>Under each rule, a page names the record that applies it (saved beside each run in {@value
 * RulesApplied#FILE}), linked to its source on GitHub at the commit, or on main.
 *
 * <p>The principles page ({@code viewer/src/test/rules/PRINCIPLES.md}) is the home page. A rule
 * follows the principles of its tags {@code @principle:<name>} and of the tags of its feature. Home
 * lists the rules of each principle, and the page of a feature names the principles of each rule.
 *
 * <pre>{@code
 * RulesWiki --out DIR [--principles FILE] [--released DIR --version v2026.11.17] [--commit SHA]
 *     RUN.ndjson...
 * }</pre>
 */
public final class RulesWiki {
  /**
   * The title of a rule: its name, in kebab case, then its title, for example {@code
   * tags-else-cellar · The tags, else Cellar, name the acts}. A name is unique in its feature.
   */
  private static final Pattern NAMED = Pattern.compile("^([a-z0-9]+(?:-[a-z0-9]+)*) · (.+)$");

  /** The tag of an example that shows a filed bug. */
  static final String KNOWN_BUG = "@known-bug";

  /** The tag of an issue's number in the Issues database. */
  private static final Pattern ISSUE = Pattern.compile("^@(ISS-\\d+)$");

  /** The tag of a principle: this prefix, then the name of the principle. */
  static final String PRINCIPLE = "@principle:";

  /** A heading of a principle on the principles page. */
  private static final Pattern HEADING = Pattern.compile("^## (.+)$");

  /** Where a section of the principles page starts: at a heading of a principle. */
  private static final Pattern SECTION = Pattern.compile("(?m)^(?=## )");

  /** A line that starts an item of a list: a dash, or a number and a full stop. */
  private static final Pattern ITEM = Pattern.compile("^(?:-|\\d+\\.) ");

  /** Where Notion opens a page by its prefixed unique id. */
  private static final String NOTION = "https://www.notion.so/";

  /** The repository's files on GitHub, followed by a commit or a branch. */
  static final String GITHUB = "https://github.com/kludgeworks/eu-legislation-viewer/blob/";

  /** The root of the viewer's sources in the repository. */
  static final String SOURCES = "viewer/src/main/java/";

  private RulesWiki() {}

  /**
   * A rule as the run or the release has it: its name, its title, its feature and group, and its
   * text.
   */
  record Text(
      String id, String title, String feature, String group, Rule rule, List<String> lines) {}

  /** Returns the name and the title of a rule, or empty if its title is not in that form. */
  private static Optional<MatchResult> title(Rule rule) {
    var named = NAMED.matcher(rule.getName());
    return named.matches() ? Optional.of(named.toMatchResult()) : Optional.empty();
  }

  public static void main(String[] args) throws IOException {
    Path out = null;
    Path principles = null;
    Path released = null;
    String version = null;
    String commit = null;
    var runs = new ArrayList<Path>();
    for (var i = 0; i < args.length; i++) {
      switch (args[i]) {
        case "--out" -> out = Path.of(args[++i]);
        case "--principles" -> principles = Path.of(args[++i]);
        case "--released" -> released = Path.of(args[++i]);
        case "--version" -> version = args[++i];
        case "--commit" -> commit = args[++i];
        default -> runs.add(Path.of(args[i]));
      }
    }
    if (out == null || runs.isEmpty() || (released != null && version == null)) {
      System.err.println(
          "Usage: RulesWiki --out DIR [--principles FILE] [--released DIR --version VERSION]"
              + " [--commit SHA] RUN.ndjson...");
      System.exit(2);
      return;
    }
    var run = Run.read(runs);
    var applied = new ArrayList<RulesApplied.Applied>();
    for (var each : runs) {
      var folder = each.toAbsolutePath().getParent();
      if (folder != null) {
        applied.addAll(RulesApplied.read(folder.resolve(RulesApplied.FILE)));
      }
    }
    var byRule = RulesApplied.byRule(RulesApplied.grouped(applied, run.documents()));
    var errors = new ArrayList<>(check(run.documents()));
    var home = principles == null ? null : Files.readString(principles);
    if (home != null) {
      errors.addAll(principles(home, run.documents()));
    }
    if (!errors.isEmpty()) {
      errors.forEach(error -> System.err.println("error: " + error));
      System.exit(1);
      return;
    }
    var before = released == null ? null : rules(features(released));
    var named = onThePage(Objects.requireNonNullElse(home, ""));
    Files.createDirectories(out);
    var sidebar = new StringBuilder(1024).append("**Business rules**\n\n");
    if (home != null) {
      Files.writeString(out.resolve("Home.md"), home(home, run.documents()));
      sidebar.append("- [[Principles|Home]]\n");
    }
    for (var document : run.documents()) {
      var feature = feature(document);
      var page = page(document, run, before, version, commit, byRule, named);
      var name = slug(feature.getName());
      Files.writeString(out.resolve(name + ".md"), page.markdown());
      sidebar
          .append("- [[")
          .append(feature.getName())
          .append('|')
          .append(name)
          .append("]]")
          .append(page.changes() > 0 ? " · draft" : "")
          .append('\n');
    }
    Files.writeString(out.resolve("_Sidebar.md"), sidebar.toString());
  }

  /**
   * The documents of the runs, and the result of each example: the worst result of its steps. An
   * example is known by its feature and its line ({@link #key}), not by Cucumber's id, because each
   * run gives a feature new ids: two runs of one feature, such as the rules and the known bugs,
   * then agree.
   */
  record Run(List<GherkinDocument> documents, Map<String, TestStepResultStatus> results) {
    static Run read(List<Path> files) throws IOException {
      var json = Json.instance().orElseThrow(() -> new IllegalStateException("No JSON provider"));
      var deserializer = json.deserializer(Envelope.class);
      var documents = new TreeMap<String, GherkinDocument>();
      var pickles = new HashMap<String, Pickle>();
      var cases = new HashMap<String, TestCase>();
      var started = new HashMap<String, TestCaseStarted>();
      var results = new HashMap<String, TestStepResultStatus>();
      for (var file : files) {
        var keys = new HashMap<String, String>();
        try (var lines = Files.lines(file)) {
          for (var line : (Iterable<String>) lines::iterator) {
            if (line.isBlank()) {
              continue;
            }
            var envelope = deserializer.readValue(line);
            envelope
                .getGherkinDocument()
                .ifPresent(doc -> {
                  documents.put(doc.getUri().orElse(""), doc);
                  keys.putAll(keys(doc));
                });
            envelope.getPickle().ifPresent(pickle -> pickles.put(pickle.getId(), pickle));
            envelope.getTestCase().ifPresent(test -> cases.put(test.getId(), test));
            envelope.getTestCaseStarted().ifPresent(start -> started.put(start.getId(), start));
            envelope
                .getTestStepFinished()
                .ifPresent(step -> {
                  var start = started.get(step.getTestCaseStartedId());
                  var test = start == null ? null : cases.get(start.getTestCaseId());
                  var pickle = test == null ? null : pickles.get(test.getPickleId());
                  var key =
                      pickle == null || pickle.getAstNodeIds().isEmpty()
                          ? null
                          : keys.get(pickle.getAstNodeIds().getFirst());
                  if (key != null) {
                    results.merge(key, step.getTestStepResult().getStatus(), Run::worse);
                  }
                });
          }
        }
      }
      return new Run(List.copyOf(documents.values()), results);
    }

    /** Returns the key of each example of {@code document}, by Cucumber's id of the example. */
    private static Map<String, String> keys(GherkinDocument document) {
      var keys = new HashMap<String, String>();
      var uri = document.getUri().orElse("");
      document
          .getFeature()
          .ifPresent(feature ->
              feature.getChildren().stream()
                  .flatMap(child -> child.getRule().stream())
                  .flatMap(rule -> rule.getChildren().stream())
                  .flatMap(child -> child.getScenario().stream())
                  .forEach(scenario -> keys.put(scenario.getId(), key(uri, scenario))));
      return keys;
    }

    /** Returns how an example is known across runs: its feature and its line. */
    static String key(String uri, Scenario scenario) {
      return uri + ":" + scenario.getLocation().getLine();
    }

    private static TestStepResultStatus worse(TestStepResultStatus a, TestStepResultStatus b) {
      return a == TestStepResultStatus.PASSED ? b : a;
    }
  }

  /**
   * Each rule has a name and an example, each example is in a rule, and no two rules of a feature
   * have the same name. No two feature files have one group: the group comes from the name of the
   * file only.
   */
  public static List<String> check(List<GherkinDocument> documents) {
    var errors = new ArrayList<String>();
    var seen = new HashMap<String, String>();
    var groups = new HashMap<String, String>();
    for (var document : documents) {
      var uri = document.getUri().orElse("?");
      var group = RulesApplied.group(document);
      var other = groups.putIfAbsent(group, uri);
      if (other != null) {
        errors.add(
            uri
                + ": its group "
                + group
                + " is also the group of "
                + other
                + ": give each feature file a name that no other feature file has");
      }
      var feature = document.getFeature().orElse(null);
      if (feature == null) {
        errors.add(uri + ": no feature");
        continue;
      }
      for (var child : feature.getChildren()) {
        child
            .getScenario()
            .ifPresent(scenario ->
                errors.add(uri + ": the example \"" + scenario.getName() + "\" is in no rule"));
        child
            .getRule()
            .ifPresent(rule -> {
              var title = title(rule);
              if (title.isEmpty()) {
                errors.add(
                    uri
                        + ": the rule \""
                        + rule.getName()
                        + "\" has no name (name · title, the name in kebab case)");
                return;
              }
              var id = title.orElseThrow().group(1);
              var before =
                  seen.putIfAbsent(RulesApplied.key(RulesApplied.group(document), id), uri);
              if (before != null) {
                errors.add(uri + ": " + id + " is also in " + before);
              }
              if (rule.getChildren().stream().noneMatch(each -> each.getScenario().isPresent())) {
                errors.add(uri + ": " + id + " has no example");
              }
            });
      }
    }
    return errors;
  }

  /** A principle of the principles page: its name, in kebab case, and its title. */
  record Principle(String id, String title) {
    /** The anchor of its heading on Home, as GitHub makes it from the heading. */
    String anchor() {
      return RulesWiki.anchor(id + " · " + title);
    }
  }

  /** The principles of the principles page by their names, in the order of the page. */
  static Map<String, Principle> onThePage(String page) {
    var principles = new LinkedHashMap<String, Principle>();
    page.lines()
        .map(HEADING::matcher)
        .filter(Matcher::matches)
        .map(heading -> NAMED.matcher(heading.group(1)))
        .filter(Matcher::matches)
        .map(named -> new Principle(named.group(1), named.group(2)))
        .forEach(principle -> principles.put(principle.id(), principle));
    return principles;
  }

  /** The names of the principles that a rule follows: those of its feature, then its own. */
  static List<String> followed(Feature feature, Rule rule) {
    return Stream.concat(names(feature.getTags()), names(rule.getTags())).distinct().toList();
  }

  private static Stream<String> names(List<Tag> tags) {
    return tags.stream()
        .map(Tag::getName)
        .filter(name -> name.startsWith(PRINCIPLE))
        .map(name -> name.substring(PRINCIPLE.length()));
  }

  /**
   * Each heading of a principle has a name and a title, and each tag of a principle names one. A
   * tag of a principle is on a rule or a feature, not on an example. The rules of two or more
   * features follow each principle.
   */
  public static List<String> principles(String page, List<GherkinDocument> documents) {
    var errors = new ArrayList<String>();
    page.lines()
        .map(HEADING::matcher)
        .filter(Matcher::matches)
        .filter(heading -> !NAMED.matcher(heading.group(1)).matches())
        .forEach(heading ->
            errors.add(
                "the principles page has the heading \""
                    + heading.group(1)
                    + "\", which has no name (name · title, the name in kebab case)"));
    var principles = onThePage(page);
    if (principles.isEmpty()) {
      errors.add("the principles page has no principle");
    }
    var followers = new HashMap<String, List<String>>();
    for (var document : documents) {
      var uri = document.getUri().orElse("?");
      var feature = document.getFeature().orElse(null);
      if (feature == null) {
        continue;
      }
      names(feature.getTags())
          .filter(name -> !principles.containsKey(name))
          .forEach(name -> errors.add(uri + ": " + unknown(name)));
      for (var child : feature.getChildren()) {
        child
            .getRule()
            .ifPresent(rule -> {
              var id = title(rule).map(named -> named.group(1)).orElseGet(rule::getName);
              names(rule.getTags())
                  .filter(name -> !principles.containsKey(name))
                  .forEach(name -> errors.add(uri + ": " + id + ": " + unknown(name)));
              followed(feature, rule)
                  .forEach(name -> {
                    var uris = followers.computeIfAbsent(name, key -> new ArrayList<>());
                    if (!uris.contains(uri)) {
                      uris.add(uri);
                    }
                  });
              rule.getChildren().stream()
                  .flatMap(each -> each.getScenario().stream())
                  .filter(scenario -> names(scenario.getTags()).findAny().isPresent())
                  .forEach(scenario ->
                      errors.add(
                          uri
                              + ": the example \""
                              + scenario.getName()
                              + "\" has a tag of a principle: tag its rule or its feature"));
            });
      }
    }
    for (var id : principles.keySet()) {
      var features = followers.getOrDefault(id, List.of()).size();
      if (features < 2) {
        errors.add(
            "the principle "
                + id
                + " is followed by the rules of "
                + features
                + (features == 1 ? " feature" : " features")
                + ": give it the rules of two or more features, or remove it");
      }
    }
    return errors;
  }

  private static String unknown(String name) {
    return "the tag " + PRINCIPLE + name + " names no principle of the principles page";
  }

  /** The principles page for the wiki: under each principle, the rules that follow it. */
  static String home(String page, List<GherkinDocument> documents) {
    var principles = onThePage(page);
    var sections = SECTION.splitAsStream(page).toList();
    var md = new StringBuilder(page.length() * 2);
    for (var i = 0; i < sections.size(); i++) {
      var section = sections.get(i);
      var heading = HEADING.matcher(section.lines().findFirst().orElse(""));
      var named = heading.matches() ? NAMED.matcher(heading.group(1)) : null;
      if (named == null || !named.matches() || !principles.containsKey(named.group(1))) {
        md.append(section);
        continue;
      }
      md.append(section.stripTrailing()).append("\n\n");
      followers(named.group(1), documents).forEach(line -> md.append(line).append('\n'));
      if (i < sections.size() - 1) {
        md.append('\n');
      }
    }
    return md.toString();
  }

  /**
   * The rules that follow a principle: a line for each feature, with a link to each rule on the
   * page of the feature.
   */
  private static List<String> followers(String principle, List<GherkinDocument> documents) {
    var lines = new ArrayList<String>();
    for (var document : documents) {
      var feature = document.getFeature().orElse(null);
      if (feature == null) {
        continue;
      }
      var page = slug(feature.getName());
      var links =
          rules(List.of(document)).values().stream()
              .filter(text -> followed(feature, text.rule()).contains(principle))
              .map(text -> "[`" + text.id() + "`](" + page + "#" + anchor(text) + ")")
              .toList();
      if (!links.isEmpty()) {
        lines.add("- [" + feature.getName() + "](" + page + "): " + String.join(", ", links));
      }
    }
    return lines;
  }

  /**
   * The anchor of the heading of a rule, as GitHub makes it from the heading. The state of the rule
   * since the release is below the heading, so the anchor does not change with it.
   */
  private static String anchor(Text text) {
    return anchor(text.id() + " · " + text.title());
  }

  private static String anchor(String heading) {
    return heading.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N} _-]", "").replace(' ', '-');
  }

  /** The features in {@code folder} and the folders in it. */
  public static List<GherkinDocument> features(Path folder) throws IOException {
    var parser = GherkinParser.builder().includeSource(false).includePickles(false).build();
    var documents = new ArrayList<GherkinDocument>();
    try (var files = Files.walk(folder)) {
      for (var file :
          files.filter(each -> each.toString().endsWith(".feature")).sorted().toList()) {
        try (var envelopes = parser.parse(file)) {
          for (var envelope : (Iterable<Envelope>) envelopes::iterator) {
            envelope.getGherkinDocument().ifPresent(documents::add);
            envelope
                .getParseError()
                .ifPresent(error -> {
                  throw new IllegalStateException(file + ": " + error.getMessage());
                });
          }
        }
      }
    }
    return documents;
  }

  /**
   * The rules of the documents by their group and name ({@link RulesApplied#key}), in the order in
   * which they stand.
   */
  static Map<String, Text> rules(List<GherkinDocument> documents) {
    var rules = new LinkedHashMap<String, Text>();
    for (var document : documents) {
      var feature = document.getFeature().orElse(null);
      if (feature == null) {
        continue;
      }
      for (var child : feature.getChildren()) {
        child
            .getRule()
            .ifPresent(rule ->
                title(rule)
                    .ifPresent(title ->
                        rules.put(
                            RulesApplied.key(RulesApplied.group(document), title.group(1)),
                            new Text(
                                title.group(1),
                                title.group(2),
                                feature.getName(),
                                RulesApplied.group(document),
                                rule,
                                lines(rule)))));
      }
    }
    return rules;
  }

  /** The text of a rule, line by line, to compare two versions of it. */
  static List<String> lines(Rule rule) {
    var lines = new ArrayList<String>();
    tagLine(rule.getTags()).ifPresent(lines::add);
    lines.add("Rule: " + rule.getName());
    // The description as one paragraph: a change of where its lines break is not a change
    var description = paragraph(rule.getDescription());
    if (!description.isEmpty()) {
      lines.add(description);
    }
    for (var child : rule.getChildren()) {
      child
          .getBackground()
          .ifPresent(background -> {
            lines.add("");
            lines.add(background.getKeyword() + ":");
            steps(background.getSteps(), lines);
          });
      child
          .getScenario()
          .ifPresent(scenario -> {
            lines.add("");
            tagLine(scenario.getTags()).ifPresent(lines::add);
            lines.add(scenario.getKeyword() + ": " + scenario.getName());
            steps(scenario.getSteps(), lines);
          });
    }
    return lines;
  }

  private static void steps(List<Step> steps, List<String> lines) {
    for (var step : steps) {
      lines.add("  " + step.getKeyword().strip() + " " + step.getText());
      step.getDataTable().ifPresent(table -> rows(table).forEach(lines::add));
      step.getDocString()
          .ifPresent(doc -> {
            lines.add("    \"\"\"");
            doc.getContent().lines().map(line -> "    " + line).forEach(lines::add);
            lines.add("    \"\"\"");
          });
    }
  }

  private static void steps(StringBuilder md, List<Step> steps) {
    for (var step : steps) {
      md.append("- **")
          .append(step.getKeyword().strip())
          .append("** ")
          .append(step.getText())
          .append('\n');
      step.getDataTable().ifPresent(table -> table(md, table.getRows()));
      step.getDocString()
          .ifPresent(doc -> {
            md.append('\n');
            doc.getContent().lines().forEach(line -> md.append("  > ").append(line).append('\n'));
            md.append('\n');
          });
    }
  }

  /** The tags as one line. */
  private static Optional<String> tagLine(List<Tag> tags) {
    var names = tags.stream().map(Tag::getName).toList();
    return names.isEmpty() ? Optional.empty() : Optional.of(String.join(" ", names));
  }

  private static Stream<String> rows(DataTable table) {
    return table.getRows().stream()
        .map(row ->
            "    | "
                + row.getCells().stream()
                    .map(TableCell::getValue)
                    .collect(Collectors.joining(" | "))
                + " |");
  }

  /** A page and the number of its rules that changed since the release. */
  record Page(String markdown, int changes) {}

  static Page page(
      GherkinDocument document,
      Run run,
      @Nullable Map<String, Text> before,
      @Nullable String version,
      @Nullable String commit,
      Map<String, List<RulesApplied.Applied>> applied,
      Map<String, Principle> principles) {
    var feature = feature(document);
    var now = rules(List.of(document));
    var md = new StringBuilder(4096);
    md.append("# ").append(feature.getName()).append("\n\n");
    var body = new StringBuilder(4096);
    var added = 0;
    var changed = 0;
    for (var text : now.values()) {
      var old = before == null ? null : before.get(RulesApplied.key(text.group(), text.id()));
      String state;
      if (before == null) {
        state = "";
      } else if (old == null) {
        state = "`New`\n\n";
        added++;
      } else if (!old.lines().equals(text.lines())) {
        state = "`Changed`\n\n";
        changed++;
      } else {
        state = "";
      }
      body.append("## ")
          .append(text.id())
          .append(" · ")
          .append(text.title())
          .append("\n\n")
          .append(state);
      principleLine(body, followed(feature, text.rule()), principles);
      tags(body, text.rule().getTags());
      body.append(markdown(text.rule().getDescription())).append("\n\n");
      appliedBy(
          body,
          applied.getOrDefault(RulesApplied.key(text.group(), text.id()), List.of()),
          text.rule(),
          commit);
      for (var child : text.rule().getChildren()) {
        child
            .getBackground()
            .ifPresent(background -> {
              body.append("**").append(background.getKeyword()).append("**\n\n");
              steps(body, background.getSteps());
              body.append('\n');
            });
        child
            .getScenario()
            .ifPresent(scenario -> example(body, scenario, run, document.getUri().orElse("")));
      }
      if (old != null && !old.lines().equals(text.lines())) {
        body.append("**What changed since ").append(version).append("**\n\n```diff\n");
        var patch = DiffUtils.diff(old.lines(), text.lines());
        UnifiedDiffUtils.generateUnifiedDiff(
                Objects.requireNonNull(version), "main", old.lines(), patch, 3)
            .forEach(line -> body.append(line).append('\n'));
        body.append("```\n\n");
      }
    }
    var removed =
        before == null
            ? List.<Text>of()
            : before.values().stream()
                .filter(old -> old.feature().equals(feature.getName()))
                .filter(old -> !now.containsKey(RulesApplied.key(old.group(), old.id())))
                .sorted(Comparator.comparing(Text::id))
                .toList();
    if (!removed.isEmpty()) {
      body.append("## Removed since ").append(version).append("\n\n");
      removed.forEach(
          old -> body.append("- ").append(old.id()).append(" · ").append(old.title()).append('\n'));
      body.append('\n');
    }
    var changes = added + changed + removed.size();
    if (before == null) {
      md.append("> **Draft.** No release has these rules yet.\n\n");
    } else if (changes == 0) {
      md.append("> As released in ").append(version).append(".\n\n");
    } else {
      md.append("> **Draft.** These rules changed on main since ")
          .append(version)
          .append(": ")
          .append(count(added, "new"))
          .append(", ")
          .append(count(changed, "changed"))
          .append(", ")
          .append(count(removed.size(), "removed"))
          .append(".\n\n");
    }
    md.append(markdown(feature.getDescription()))
        .append("\n\n")
        .append(body)
        .append("---\n\n_Generated from `")
        .append(document.getUri().orElse("?").replaceFirst("^classpath:", ""))
        .append('`')
        .append(commit == null ? "" : " at " + commit)
        .append(
            ", with the result of each example in that run. Do not edit this page: change the"
                + " feature._\n");
    return new Page(md.toString(), changes);
  }

  /**
   * Writes the records that apply a rule, each linked to its source. A rule whose examples are all
   * known bugs has no record.
   */
  private static void appliedBy(
      StringBuilder md, List<RulesApplied.Applied> applied, Rule rule, @Nullable String commit) {
    if (applied.isEmpty()) {
      if (RulesApplied.onlyKnownBugs(rule)) {
        md.append("_Applied by no class yet: its examples are known bugs._\n\n");
      }
      return;
    }
    var ref = commit == null ? "main" : commit;
    md.append("_Applied by_ ")
        .append(
            String.join(
                ", ",
                applied.stream()
                    .sorted(Comparator.comparing(RulesApplied.Applied::shown))
                    .map(each ->
                        "[`"
                            + each.shown()
                            + "`]("
                            + GITHUB
                            + ref
                            + "/"
                            + SOURCES
                            + each.source()
                            + ")")
                    .toList()))
        .append("\n\n");
  }

  /** Writes the principles that a rule follows, each linked to its heading on Home. */
  private static void principleLine(
      StringBuilder md, List<String> names, Map<String, Principle> principles) {
    if (names.isEmpty()) {
      return;
    }
    md.append("Principles: ")
        .append(
            String.join(
                ", ",
                names.stream()
                    .map(name -> {
                      var principle = principles.get(name);
                      return principle == null
                          ? "`" + name + "`"
                          : "[" + principle.title() + "](Home#" + principle.anchor() + ")";
                    })
                    .toList()))
        .append("\n\n");
  }

  private static void example(StringBuilder md, Scenario scenario, Run run, String uri) {
    var result = run.results().get(Run.key(uri, scenario));
    md.append("**")
        .append(scenario.getKeyword())
        .append(": ")
        .append(scenario.getName())
        .append("** ")
        .append(
            result == null
                ? "· not run"
                : result == TestStepResultStatus.PASSED
                    ? "✓"
                    : "✗ " + result.name().toLowerCase(Locale.ROOT))
        .append("\n\n");
    tags(md, scenario.getTags());
    steps(md, scenario.getSteps());
    md.append('\n');
  }

  /**
   * Writes the tags, if there are any: a known bug as a warning, with a link to its issue, and any
   * other tag as it is.
   */
  private static void tags(StringBuilder md, List<Tag> tags) {
    if (tags.isEmpty()) {
      return;
    }
    var names = tags.stream().map(Tag::getName).toList();
    var issue =
        names.stream()
            .map(ISSUE::matcher)
            .filter(Matcher::matches)
            .findFirst()
            .map(matched -> matched.group(1))
            .map(number -> "[" + number + "](" + NOTION + number + ")");
    if (names.contains(KNOWN_BUG)) {
      md.append("> ⚠ **Known bug.** This example shows a bug that is filed")
          .append(issue.map(link -> ": " + link).orElse(""))
          .append(".\n\n");
    }
    var others =
        names.stream()
            .filter(name -> !name.equals(KNOWN_BUG) && !ISSUE.matcher(name).matches())
            .filter(name -> !name.startsWith(PRINCIPLE))
            .map(name -> "`" + name + "`")
            .toList();
    if (!others.isEmpty()) {
      md.append("Tags: ").append(String.join(" ", others)).append("\n\n");
    }
  }

  private static void table(StringBuilder md, List<TableRow> rows) {
    md.append('\n');
    for (var i = 0; i < rows.size(); i++) {
      md.append("  |");
      for (var cell : rows.get(i).getCells()) {
        md.append(' ').append(cell.getValue().replace("|", "\\|")).append(" |");
      }
      md.append('\n');
      if (i == 0) {
        md.append("  |").repeat(" --- |", rows.get(i).getCells().size()).append('\n');
      }
    }
    md.append('\n');
  }

  private static Feature feature(GherkinDocument document) {
    return document.getFeature().orElseThrow();
  }

  private static String paragraph(String description) {
    return description.lines().map(String::strip).collect(Collectors.joining(" ")).strip();
  }

  /**
   * A description as Markdown: its paragraphs, and its lists with one item on each line. A line
   * indented more than its item continues the item.
   */
  static String markdown(String description) {
    var md = new StringBuilder();
    var item = false;
    var blank = false;
    var indent = 0;
    for (var line : description.lines().toList()) {
      var text = line.strip();
      if (text.isEmpty()) {
        blank = !md.isEmpty();
        continue;
      }
      var at = line.length() - line.stripLeading().length();
      if (ITEM.matcher(text).find()) {
        md.append(md.isEmpty() ? "" : item && !blank ? "\n" : "\n\n").append(text);
        item = true;
        indent = at;
      } else if (!blank && !md.isEmpty() && (!item || at > indent)) {
        md.append(' ').append(text);
      } else {
        md.append(md.isEmpty() ? "" : "\n\n").append(text);
        item = false;
      }
      blank = false;
    }
    return md.toString();
  }

  private static String count(int n, String what) {
    return n + " " + what;
  }

  /** The name of a feature's page: its words joined by hyphens, as the wiki names pages. */
  static String slug(String name) {
    return name.replaceAll("[^\\p{L}\\p{N} ]", "").strip().replaceAll("\\s+", "-");
  }
}
