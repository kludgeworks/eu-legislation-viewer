// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.build.rules.KnownBugs;
import org.junit.jupiter.api.Test;

/**
 * Runs the ingest's examples tagged {@code @known-bug}, and checks that each still fails ({@link
 * KnownBugs}). The rules run leaves them out (IngestRules), so it stays green.
 */
@SuppressWarnings("NewClassNamingConvention")
class IngestKnownBugs {
  @Test
  void eachKnownBugStillFails() {
    var result =
        KnownBugs.run(
            "rules.ingest", "dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra");

    result.failing().forEach(System.out::println);
    assertThat(result.problems()).as("the known bugs").isEmpty();
    System.out.printf("%d known bugs, each still failing%n", result.count());
  }
}
