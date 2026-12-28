// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.testsperline.sample;

import java.util.stream.Stream;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** A made-up test class whose source of arguments fails. The listener test runs it. */
@NullMarked
public class FailingArguments {
  static Stream<Integer> numbers() {
    throw new IllegalStateException("The arguments fail");
  }

  @ParameterizedTest
  @MethodSource("numbers")
  void square(int n) {
    Trace.hit("call " + n);
  }
}
