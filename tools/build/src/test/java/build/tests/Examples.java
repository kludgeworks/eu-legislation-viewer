// SPDX-License-Identifier: MIT
package build.tests;

import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

/** The test classes that {@link SuiteRunnerTest} runs. Two of them are wrong on purpose. */
@NullMarked
final class Examples {
  private Examples() {}

  static class Passes {
    @Test
    void passes() {}
  }

  static class Exits {
    @SuppressWarnings("PMD.DoNotTerminateVM") // the runner must notice this
    @Test
    void exits() {
      System.exit(0);
    }
  }

  static class Fails {
    @Test
    void fails() {
      throw new AssertionError("the reason of the failure");
    }
  }
}
