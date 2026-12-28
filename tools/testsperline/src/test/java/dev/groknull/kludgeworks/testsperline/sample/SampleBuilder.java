// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.testsperline.sample;

import org.jspecify.annotations.NullMarked;

/** Stands in for a generated class: the test gives the reader no source file for it. */
@NullMarked
public final class SampleBuilder {
  private SampleBuilder() {}

  public static int with(int x) {
    return Sample.one(x);
  }
}
