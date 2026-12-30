// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.testsperline;

import com.google.errorprone.annotations.FormatMethod;
import com.google.errorprone.annotations.FormatString;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;

/**
 * The tests per method of one module. A field {@code secondOrder} is the value of the run in the
 * second order when it is different from the first: then the start of a context or a fixture of a
 * class gives the first test more than its own. The starts of test classes and the containers that
 * fail are rows of the kind "fixture", which {@link Totals#tests} does not count.
 */
record Report(
    String module,
    boolean ordered,
    Totals totals,
    List<Failure> failed,
    List<String> generated,
    List<MethodRow> methods,
    List<TestRow> tests) {
  static final String CAUTION =
      "A hit is not a check: a test that runs a method does not by this check what the method"
          + " does. A flag is not a reason to delete a test.";
  private static final int TOP = 30;
  private static final String FIXTURE = "fixture";

  /** The tests (not the starts of test classes), the starts, and the methods hit of all. */
  record Totals(int tests, int classStarts, long methodsHit, int methods) {}

  /** A test that failed in the run "first" or "second". */
  record Failure(String test, String run, String status) {}

  /** A method with its tests, and the tests of each line. */
  record MethodRow(
      String method,
      String ring,
      int tests,
      SortedMap<String, Integer> kinds,
      List<String> names,
      @Nullable Integer secondOrder,
      SortedMap<String, Integer> lines) {}

  /** A test. For a JUnit test, {@code byExamples} tells if passing rule examples hit each line. */
  record TestRow(
      String test,
      String kind,
      String status,
      int methods,
      List<String> onlyMethods,
      @Nullable List<String> secondOrder,
      @Nullable Boolean byExamples) {}

  /** What one order says: the tests of each method and of each line. */
  private record Counts(Map<String, List<Runs.Test>> tests, Map<String, Integer> lines) {
    static Counts of(Runs runs) {
      var counts = new Counts(new HashMap<>(), new HashMap<>());
      for (var test : runs.tests().values()) {
        if (!FIXTURE.equals(test.kind())) {
          test.hits()
              .methods()
              .forEach(m -> counts.tests().computeIfAbsent(m, k -> new ArrayList<>()).add(test));
          test.hits().lines().forEach(l -> counts.lines().merge(l, 1, Integer::sum));
        }
      }
      return counts;
    }

    int count(String method) {
      return tests.getOrDefault(method, List.of()).size();
    }

    List<String> only(Runs.Test test) {
      return test.hits().methods().stream().filter(m -> count(m) == 1).toList();
    }
  }

  static Report of(String module, ModuleCode code, Runs first, @Nullable Runs second) {
    var counts = Counts.of(first);
    var other = second == null ? null : Counts.of(second);
    var methods = new ArrayList<MethodRow>();
    for (var method : code.methods().values()) {
      var hit = counts.tests().getOrDefault(method.key(), List.of());
      var kinds = new TreeMap<String, Integer>();
      hit.forEach(t -> kinds.merge(t.kind(), 1, Integer::sum));
      var lines = new TreeMap<String, Integer>();
      method.lines().forEach(l -> lines.put(l, counts.lines().getOrDefault(l, 0)));
      Integer moved =
          other == null || other.count(method.key()) == hit.size()
              ? null
              : other.count(method.key());
      methods.add(
          new MethodRow(
              method.key(),
              method.ring(),
              hit.size(),
              kinds,
              hit.stream().map(Runs.Test::name).sorted().toList(),
              moved,
              lines));
    }
    var exampleLines = new HashSet<String>();
    first.tests().values().stream()
        .filter(t -> "feature".equals(t.kind()) && first.passedExamples().contains(t.name()))
        .forEach(t -> exampleLines.addAll(t.hits().lines()));
    var tests = new ArrayList<TestRow>();
    for (var test : first.tests().values()) {
      var only = FIXTURE.equals(test.kind()) ? List.<String>of() : counts.only(test);
      var again = second == null ? null : second.tests().get(test.name());
      var otherOnly =
          other == null || FIXTURE.equals(test.kind())
              ? only
              : again == null ? List.<String>of() : other.only(again);
      tests.add(
          new TestRow(
              test.name(),
              test.kind(),
              test.status(),
              test.hits().methods().size(),
              only,
              otherOnly.equals(only) ? null : otherOnly,
              Set.of("feature", "known-bugs", FIXTURE).contains(test.kind())
                  ? null
                  : !test.hits().lines().isEmpty()
                      && exampleLines.containsAll(test.hits().lines())));
    }
    var failed = new ArrayList<Failure>();
    failures(first, "first", failed);
    if (second != null) {
      failures(second, "second", failed);
    }
    var starts = (int) tests.stream().filter(t -> FIXTURE.equals(t.kind())).count();
    var totals =
        new Totals(
            tests.size() - starts,
            starts,
            methods.stream().filter(m -> m.tests() > 0).count(),
            methods.size());
    return new Report(
        module, second != null, totals, failed, List.copyOf(code.generated()), methods, tests);
  }

  private static void failures(Runs runs, String run, List<Failure> into) {
    runs.tests().values().stream()
        .filter(t -> "FAILED".equals(t.status()))
        .forEach(t -> into.add(new Failure(t.name(), run, t.status())));
  }

  /** Returns the methods whose number of tests is different in the second order. */
  List<MethodRow> moved() {
    return methods.stream().filter(m -> m.secondOrder() != null).toList();
  }

  void write(Path folder) throws IOException {
    Files.createDirectories(folder);
    Files.writeString(folder.resolve(module + ".md"), markdown());
    Files.writeString(
        folder.resolve(module + ".json"),
        JsonMapper.builder().build().writerWithDefaultPrettyPrinter().writeValueAsString(this));
  }

  String markdown() {
    var real = tests.stream().filter(t -> !FIXTURE.equals(t.kind())).toList();
    var text = new StringBuilder();
    line(text, "# Tests per method: %s%n", module);
    if (failed.isEmpty()) {
      line(text, "No test failed in a run.%n");
    } else {
      line(text, "## Tests that failed%n");
      line(text, "A failed test still hit its methods, so it counts.%n");
      failed.forEach(f -> line(text, "- `%s`: %s in the %s run", f.test(), f.status(), f.run()));
      line(text, "");
    }
    line(text, "%s%n", CAUTION);
    line(
        text,
        "%d tests (%s), and %d starts of test classes, which are rows of their own and count as no"
            + " test. %d of %d methods hit. Left out: %d generated classes (their source file is"
            + " not in the repository) and synthetic methods. %s%n",
        totals.tests(),
        real.stream()
            .collect(Collectors.groupingBy(TestRow::kind, TreeMap::new, Collectors.counting())),
        totals.classStarts(),
        totals.methodsHit(),
        totals.methods(),
        generated.size(),
        ordered
            ? "A second run had another order. \"Moves\" marks a count or a list that it changed:"
                + " the start of a context, a fixture of a class or the state of a database gave"
                + " it to the first test."
            : "No second order ran, so nothing is marked.");
    line(text, "## The %d methods with the most tests%n", TOP);
    line(text, "| Tests | Kinds | Method | Second order |%n|---:|---|---|---:|");
    var hottest = new ArrayList<>(methods);
    hottest.sort(
        Comparator.comparingInt(MethodRow::tests).reversed().thenComparing(MethodRow::method));
    hottest
        .subList(0, Math.min(TOP, hottest.size()))
        .forEach(m -> row(text, m.tests(), m.kinds(), code(m.method()), moves(m.secondOrder())));
    line(text, "%n## Methods of the domain ring and of the rule records that no test hits%n");
    methods.stream()
        .filter(m -> m.tests() == 0 && !"other".equals(m.ring()))
        .forEach(m -> line(text, "- %s: %s", m.ring(), code(m.method())));
    var nothing = real.stream().filter(t -> t.onlyMethods().isEmpty()).toList();
    line(text, "%n## Tests that hit no method of their own%n");
    line(text, "%d of %d tests. By class or feature:%n", nothing.size(), real.size());
    nothing.stream()
        .collect(Collectors.groupingBy(t -> owner(t.test()), TreeMap::new, Collectors.counting()))
        .forEach((owner, count) -> line(text, "- `%s`: %d", owner, count));
    line(text, "%n## JUnit tests whose lines passing rule examples hit, each line%n");
    line(text, "| Test | Kind | Methods | Second order |%n|---|---|---:|---|");
    real.stream()
        .filter(t -> Boolean.TRUE.equals(t.byExamples()))
        .forEach(t -> row(text, code(t.test()), t.kind(), t.methods(), moves(t.secondOrder())));
    return text.toString();
  }

  private static String moves(@Nullable Object other) {
    return other == null ? "" : "moves (" + other + ")";
  }

  private static String code(String name) {
    return "`" + name + "`";
  }

  private static void row(StringBuilder text, Object... cells) {
    text.append(
        Arrays.stream(cells).map(String::valueOf).collect(Collectors.joining(" | ", "| ", " |\n")));
  }

  /** The class of a JUnit test, or the feature of a rule example. */
  private static String owner(String test) {
    var end = test.indexOf('#');
    return end >= 0 ? test.substring(0, end) : test.replaceFirst(":\\d+$", "");
  }

  @FormatMethod
  private static void line(StringBuilder text, @FormatString String format, Object... values) {
    text.append(String.format(Locale.ROOT, format, values)).append('\n');
  }
}
