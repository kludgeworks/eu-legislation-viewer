// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.testsperline.sample;

import java.util.stream.Stream;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** A made-up test class whose source of arguments fails. The listener test runs it. */
@NullMarked
class FailingArguments {
  // Only JUnit calls it, by reflection: @DoNotCall would guard no caller.
  @SuppressWarnings("DoNotCallSuggester")
  static Stream<Integer> numbers() {
    throw new IllegalStateException("The arguments fail");
  }

  // Input for a test of the tool, which asserts on what it records.
  @SuppressWarnings("PMD.UnitTestShouldIncludeAssert")
  @ParameterizedTest
  @MethodSource("numbers")
  void square(int n) {
    Trace.hit("call " + n);
  }
}
