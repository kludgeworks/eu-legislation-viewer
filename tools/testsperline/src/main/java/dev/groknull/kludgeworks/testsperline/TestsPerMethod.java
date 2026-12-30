// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.testsperline;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Writes the report of tests per method of one module from the runs of its tests, for {@code mise
 * run test:coverage-map}.
 *
 * <pre>
 * TestsPerMethod --module NAME --package FOLDER --jar JAR... --sources FOLDER... --out FOLDER
 *     [--verify] --first RUN... [--second RUN...]
 * </pre>
 *
 * <p>With {@code --verify} (the same order two times) it fails when a count is different.
 */
// It is a tool and not a test, although its name starts with "Tests".
@SuppressWarnings("PMD.TestClassWithoutTestCases")
public final class TestsPerMethod {
  private TestsPerMethod() {}

  private static final Set<String> VALUES = Set.of("--module", "--package", "--out");
  private static final String VERIFY = "--verify";

  public static void main(String[] args) throws IOException {
    var values = new HashMap<String, String>();
    var lists = new HashMap<String, List<Path>>();
    var into = lists.computeIfAbsent("--jar", k -> new ArrayList<>());
    for (int i = 0; i < args.length; i++) {
      if (VALUES.contains(args[i])) {
        values.put(args[i], args[++i]);
      } else if (VERIFY.equals(args[i])) {
        values.put(args[i], "true");
      } else if (args[i].startsWith("--")) {
        into = lists.computeIfAbsent(args[i], k -> new ArrayList<>());
      } else {
        into.add(Path.of(args[i]));
      }
    }
    var module = values.getOrDefault("--module", "");
    var verify = values.containsKey(VERIFY);
    var second = lists.getOrDefault("--second", List.of());
    var code =
        new ModuleCode(
            values.getOrDefault("--package", ""), lists.getOrDefault("--sources", List.of()));
    for (var jar : lists.get("--jar")) {
      code.addJar(jar);
    }
    var report =
        Report.of(
            module,
            code,
            Runs.read(code, lists.getOrDefault("--first", List.of())),
            second.isEmpty() ? null : Runs.read(code, second));
    report.write(Path.of(values.getOrDefault("--out", "")));
    var moved = report.moved();
    System.out.printf(
        Locale.ROOT,
        "%s: %d methods, %d tests and %d starts of test classes; %d counts move in the second"
            + " run.%n",
        module,
        report.totals().methods(),
        report.totals().tests(),
        report.totals().classStarts(),
        moved.size());
    report
        .failed()
        .forEach(f ->
            System.out.printf(
                Locale.ROOT, "%s: %s in the %s run: %s%n", module, f.status(), f.run(), f.test()));
    if (verify && !moved.isEmpty()) {
      moved.stream()
          .limit(20)
          .forEach(m ->
              System.err.printf(
                  Locale.ROOT, "%s: %d tests, then %d%n", m.method(), m.tests(), m.secondOrder()));
      System.err.println("The two runs in the same order gave different counts.");
      System.exit(1);
    }
  }
}
