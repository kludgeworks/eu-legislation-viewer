// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.testsperline.sample;

import java.util.function.IntSupplier;
import org.jspecify.annotations.NullMarked;

/** A made-up class with a known answer for the reader: a static initialiser and a lambda. */
@NullMarked
public final class Sample {
  private static final int BASE = Integer.parseInt("1");

  private Sample() {}

  public static int one(int x) {
    return x + BASE;
  }

  public static int two(int x) {
    IntSupplier twice = () -> x * 2;
    return twice.getAsInt();
  }
}
