// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.testsperline.sample;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.jspecify.annotations.NullMarked;

/** Stands in for the probes of JaCoCo: the made-up tests note here what they ran. */
@NullMarked
public final class Trace {
  private static final List<String> HITS = new CopyOnWriteArrayList<>();

  private Trace() {}

  public static void hit(String what) {
    HITS.add(what);
  }

  /** Returns the hits since the last call, and forgets them. */
  public static List<String> take() {
    var hits = List.copyOf(HITS);
    HITS.clear();
    return hits;
  }
}
