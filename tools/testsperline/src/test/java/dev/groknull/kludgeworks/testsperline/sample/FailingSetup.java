// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.testsperline.sample;

import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** A made-up test class whose {@code @BeforeAll} fails. The listener test runs it. */
@NullMarked
class FailingSetup {
  // Only JUnit calls it, by reflection: @DoNotCall would guard no caller.
  @SuppressWarnings("DoNotCallSuggester")
  @BeforeAll
  static void setUp() {
    throw new IllegalStateException("The setup fails");
  }

  // Input for a test of the tool, which asserts on what it records.
  @SuppressWarnings("PMD.UnitTestShouldIncludeAssert")
  @Test
  void neverRuns() {
    Trace.hit("never");
  }
}
