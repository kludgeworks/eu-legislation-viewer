// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer;

import dev.groknull.kludgeworks.eu.legislation.viewer.testing.ContainersConfiguration;
import org.springframework.boot.SpringApplication;

/**
 * Runs the viewer locally, with its store and Grafana in containers. The containers come from
 * {@link ContainersConfiguration} and {@link ObservabilityContainers}. This is Spring Boot's test
 * main, so only Docker is necessary. Run it with {@code mise run app:dev} or {@code bazel run
 * //viewer:dev}.
 */
// A main class to run, not a class of tests.
@SuppressWarnings("PMD.TestClassWithoutTestCases")
public final class TestViewerApplication {

  private TestViewerApplication() {}

  public static void main(String[] args) {
    SpringApplication.from(ViewerApplication::main)
        .with(ContainersConfiguration.class, ObservabilityContainers.class)
        .run(args);
  }
}
