// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.testsperline.sample;

import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** A made-up test class whose {@code @BeforeAll} fails. The listener test runs it. */
@NullMarked
public class FailingSetup {
  @BeforeAll
  static void setUp() {
    throw new IllegalStateException("The setup fails");
  }

  @Test
  void neverRuns() {
    Trace.hit("never");
  }
}
