// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.testsperline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import dev.groknull.kludgeworks.testsperline.sample.FailingArguments;
import dev.groknull.kludgeworks.testsperline.sample.FailingSetup;
import dev.groknull.kludgeworks.testsperline.sample.Parametrised;
import dev.groknull.kludgeworks.testsperline.sample.Trace;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.platform.launcher.core.LauncherConfig;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;

/** The listener in a run of made-up test classes, with a stand-in for the JaCoCo agent. */
class PerTestListenerTest {
  @Test
  void givesTheArgumentsToTheFirstCallAndTheSetupToTheFixture(@TempDir Path run)
      throws IOException {
    var hits = run(run, Parametrised.class);

    assertThat(hits.get("fixture:Parametrised")).containsExactly("setup");
    assertThat(hits.get("Parametrised#square[1]")).containsExactly("arguments", "call 1");
    assertThat(hits.get("Parametrised#square[2]")).containsExactly("call 2");
  }

  @Test
  void recordsAFailedContainerAsAFixtureThatTheReportNames(@TempDir Path run) throws IOException {
    run(run, FailingSetup.class, FailingArguments.class);
    var code = new ModuleCode("none/", List.of());
    var report = Report.of("sample", code, Runs.read(code, List.of(run)), null);

    assertThat(report.failed())
        .extracting(Report.Failure::test)
        .containsExactlyInAnyOrder("fixture:FailingSetup", "FailingArguments#square");
    assertThat(report.tests()).extracting(Report.TestRow::kind).containsOnly("fixture");
    assertThat(report.totals().tests()).isZero();
  }

  /** Runs the classes, and returns the hits of each row of the index by its name. */
  private static Map<String, List<String>> run(Path run, Class<?>... classes) throws IOException {
    var sessions = new HashMap<String, List<String>>();
    Trace.take();
    var listener =
        new PerTestListener(
            (name, next) -> {
              sessions.put(name, Trace.take());
              return new byte[0];
            },
            run);
    var request = LauncherDiscoveryRequestBuilder.request();
    for (var type : classes) {
      request.selectors(selectClass(type));
    }
    LauncherFactory.create(
            LauncherConfig.builder()
                .enableTestExecutionListenerAutoRegistration(false)
                .addTestExecutionListeners(listener)
                .build())
        .execute(request.build());
    var hits = new HashMap<String, List<String>>();
    for (var line :
        Files.readAllLines(run.resolve(PerTestListener.INDEX), StandardCharsets.UTF_8)) {
      var field = line.split("\t", -1);
      hits.put(field[2], sessions.getOrDefault(field[0], List.of()));
    }
    return hits;
  }
}
