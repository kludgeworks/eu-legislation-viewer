// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.testsperline;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The report on made-up runs in two orders. */
class ReportTest {
  @Test
  void marksWhatTheSecondOrderMovesAndWritesBothFiles(@TempDir Path out) throws IOException {
    var code = new ModuleCode("p/", List.of());
    method(code, "model/A.a()", "domain", "model/A.java:3");
    method(code, "model/A.b()", "domain", "model/A.java:7");
    method(code, "R.answer()", "rule", "R.java:4");
    var first = new Runs();
    test(first, "ATest#one", "domain", Set.of("model/A.a()"), Set.of("model/A.java:3"));
    test(first, "rules/a.feature:3", "feature", Set.of("model/A.a()"), Set.of("model/A.java:3"));
    test(
        first,
        "ATest#two",
        "domain",
        Set.of("model/A.a()", "model/A.b()"),
        Set.of("model/A.java:3", "model/A.java:7"));
    test(first, "fixture:ATest", "fixture", Set.of("model/A.b()"), Set.of("model/A.java:7"));
    first.passedExamples().add("rules/a.feature:3");
    var second = new Runs();
    test(second, "ATest#one", "domain", Set.of("model/A.a()"), Set.of("model/A.java:3"));
    test(second, "rules/a.feature:3", "feature", Set.of("model/A.a()"), Set.of("model/A.java:3"));
    test(second, "ATest#two", "domain", Set.of("model/A.a()"), Set.of("model/A.java:3"));

    var report = Report.of("sample", code, first, second);
    report.write(out);

    assertThat(report.moved()).extracting(Report.MethodRow::method).containsExactly("model/A.b()");
    assertThat(report.moved().getFirst().secondOrder()).isZero();
    var two =
        report.tests().stream().filter(t -> t.test().equals("ATest#two")).findFirst().orElseThrow();
    assertThat(two.onlyMethods()).containsExactly("model/A.b()");
    assertThat(two.secondOrder()).isEmpty();
    assertThat(out.resolve("sample.md"))
        .content(UTF_8)
        .contains(Report.CAUTION)
        .contains("- rule: `R.answer()`")
        .contains("| `ATest#one` | domain | 1 |");
    assertThat(out.resolve("sample.json"))
        .content(UTF_8)
        .contains("\"module\" : \"sample\"")
        .contains("\"secondOrder\" : 0");
  }

  @Test
  void namesEachFailedTestAtTheTopAndCountsTheStartsOfClassesApart(@TempDir Path out)
      throws IOException {
    var code = new ModuleCode("p/", List.of());
    method(code, "model/A.a()", "domain", "model/A.java:3");
    var first = new Runs();
    test(first, "fixture:ATest", "fixture", Set.of(), Set.of());
    test(first, "ATest#one", "domain", Set.of("model/A.a()"), Set.of("model/A.java:3"));
    var second = new Runs();
    second
        .tests()
        .put(
            "ATest#one",
            new Runs.Test(
                "ATest#one",
                "domain",
                "FAILED",
                new ModuleCode.Hits(new TreeSet<>(), new TreeSet<>())));

    var report = Report.of("sample", code, first, second);
    report.write(out);

    assertThat(report.failed())
        .containsExactly(new Report.Failure("ATest#one", "second", "FAILED"));
    assertThat(report.totals()).isEqualTo(new Report.Totals(1, 1, 1, 1));
    assertThat(out.resolve("sample.md"))
        .content(UTF_8)
        .startsWith("# Tests per method: sample\n\n## Tests that failed\n")
        .contains("- `ATest#one`: FAILED in the second run")
        .contains("1 tests ({domain=1}), and 1 starts of test classes");
    assertThat(out.resolve("sample.json"))
        .content(UTF_8)
        .contains("\"run\" : \"second\"")
        .contains("\"classStarts\" : 1");
  }

  private static void method(ModuleCode code, String key, String ring, String line) {
    code.methods().put(key, new ModuleCode.Method(key, ring, new TreeSet<>(Set.of(line))));
  }

  private static void test(
      Runs runs, String name, String kind, Set<String> methods, Set<String> lines) {
    runs.tests()
        .put(
            name,
            new Runs.Test(
                name,
                kind,
                "SUCCESSFUL",
                new ModuleCode.Hits(new TreeSet<>(methods), new TreeSet<>(lines))));
  }
}
