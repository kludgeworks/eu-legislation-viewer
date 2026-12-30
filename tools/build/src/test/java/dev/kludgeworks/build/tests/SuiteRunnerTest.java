// SPDX-License-Identifier: MIT
package dev.kludgeworks.build.tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Runs small test classes with the runner. */
@NullMarked
class SuiteRunnerTest {
  private static final String PASSES = Examples.Passes.class.getName();
  private static final String EXITS = Examples.Exits.class.getName();
  private static final String FAILS = Examples.Fails.class.getName();

  @TempDir private Path folder;

  private final StringWriter printed = new StringWriter();

  @Test
  void passesWhenAllTestsPass() throws IOException {
    assertThat(run(List.of(PASSES), "")).isTrue();
    assertThat(printed.toString()).contains("1 tests in 1 classes, 0 failed");
  }

  @Test
  void failsWhenOneTestFails() throws IOException {
    assertThat(run(List.of(PASSES, FAILS), "")).isFalse();
    assertThat(printed.toString()).contains("the reason of the failure");
    assertThat(folder.resolve("test.xml")).content().contains("the reason of the failure");
  }

  @Test
  void failsWhenNoTestIsSelected() throws IOException {
    assertThat(run(List.of(), "")).isFalse();
    assertThat(run(List.of(PASSES), "NoSuchClass")).isFalse();
  }

  @Test
  void runsOnlyTheClassesOfTheFilter() throws IOException {
    assertThat(run(List.of(PASSES, FAILS), "Examples$Passes")).isTrue();
  }

  @Test
  void writesOneReport() throws IOException {
    run(List.of(PASSES), "");

    var xml = Files.readString(folder.resolve("test.xml"));
    assertThat(xml).startsWith("<testsuites>").containsOnlyOnce("<testcase ");
  }

  @Test
  void failsWhenATestStopsTheJvm() throws IOException, InterruptedException {
    var java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    var classes = System.getProperty("java.class.path");
    var command = List.of(java, "-cp", classes, SuiteRunner.class.getName(), EXITS, PASSES);
    var log = folder.resolve("log.txt");
    var builder =
        new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile());
    // Bazel sets these for this test itself.
    builder.environment().keySet().removeAll(List.of("TESTBRIDGE_TEST_ONLY", "XML_OUTPUT_FILE"));

    assertThat(builder.start().waitFor()).isEqualTo(1);
    assertThat(log).content().contains("The JVM stopped before all tests had run.");
  }

  private boolean run(List<String> classes, String filter) throws IOException {
    var xml = folder.resolve("test.xml").toString();
    return SuiteRunner.run(classes, filter, xml, new PrintWriter(printed, true));
  }
}
