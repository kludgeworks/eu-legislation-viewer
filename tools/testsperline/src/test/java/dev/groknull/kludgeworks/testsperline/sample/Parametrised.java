// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.testsperline.sample;

import java.util.stream.IntStream;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** A made-up test class whose first test is parametrised. The listener test runs it. */
@NullMarked
class Parametrised {
  @BeforeAll
  static void setUp() {
    Trace.hit("setup");
  }

  static IntStream numbers() {
    Trace.hit("arguments");
    return IntStream.rangeClosed(1, 2);
  }

  // Input for a test of the tool, which asserts on what it records.
  @SuppressWarnings("PMD.UnitTestShouldIncludeAssert")
  @ParameterizedTest
  @MethodSource("numbers")
  void square(int n) {
    Trace.hit("call " + n);
  }
}
