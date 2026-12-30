// SPDX-License-Identifier: MIT
package dev.kludgeworks.build.tests;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.fail;

import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

/** The test classes that {@link SuiteRunnerTest} runs. Two of them are wrong on purpose. */
@NullMarked
final class Examples {
  private Examples() {}

  static class Passes {
    @Test
    void passes() {
      assertDoesNotThrow(() -> {}, "it passes");
    }
  }

  static class Exits {
    @SuppressWarnings("PMD.DoNotTerminateVM") // the runner must notice this
    @Test
    void exits() {
      System.exit(0);
      fail("the JVM is still running");
    }
  }

  static class Fails {
    @Test
    void fails() {
      fail("the reason of the failure");
    }
  }
}
