// SPDX-License-Identifier: MIT
package dev.kludgeworks.build.tests;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;
import org.junit.platform.reporting.legacy.xml.LegacyXmlReportGeneratingListener;

/** Runs the test classes that its arguments name in one JVM, and writes the XML report of Bazel. */
@NullMarked
public final class SuiteRunner {
  private SuiteRunner() {}

  public static void main(String[] classes) throws IOException {
    // --test_filter: a part of the name of a class.
    var filter = System.getenv().getOrDefault("TESTBRIDGE_TEST_ONLY", "");
    // To close the writer closes System.out also, so it is only flushed.
    @SuppressWarnings("PMD.CloseResource")
    var out = new PrintWriter(System.out, true, StandardCharsets.UTF_8);
    // A test that calls System.exit(0) must not make the target pass.
    var early =
        new Thread(() -> {
          System.err.println("The JVM stopped before all tests had run.");
          Runtime.getRuntime().halt(1);
        });
    Runtime.getRuntime().addShutdownHook(early);
    var passed = run(List.of(classes), filter, System.getenv("XML_OUTPUT_FILE"), out);
    out.flush();
    Runtime.getRuntime().removeShutdownHook(early);
    System.exit(passed ? 0 : 1);
  }

  /** Returns whether the classes have tests and all of them pass. */
  static boolean run(List<String> classes, String filter, @Nullable String xml, PrintWriter out)
      throws IOException {
    var selected = classes.stream().filter(name -> name.contains(filter)).toList();
    var request =
        LauncherDiscoveryRequestBuilder.request()
            .selectors(selected.stream().map(DiscoverySelectors::selectClass).toList())
            .build();
    var reports = Files.createTempDirectory("reports");
    var listener = new SummaryGeneratingListener();
    LauncherFactory.create()
        .execute(request, listener, new LegacyXmlReportGeneratingListener(reports, out));
    if (xml != null) {
      writeXml(reports, Path.of(xml));
    }
    var summary = listener.getSummary();
    summary.printFailuresTo(out, 25);
    out.printf(
        Locale.ROOT,
        "%d tests in %d classes, %d failed%n",
        summary.getTestsFoundCount(),
        selected.size(),
        summary.getTotalFailureCount());
    return summary.getTotalFailureCount() == 0 && summary.getTestsFoundCount() > 0;
  }

  /** JUnit writes a file for each engine. Bazel reads one file. */
  private static void writeXml(Path reports, Path out) throws IOException {
    var xml = new StringBuilder("<testsuites>\n");
    try (var files = Files.list(reports)) {
      for (var file : files.sorted().toList()) {
        xml.append(Files.readString(file).replaceFirst("<\\?xml[^>]*\\?>", ""));
      }
    }
    Files.writeString(out, xml.append("</testsuites>\n"));
  }
}
