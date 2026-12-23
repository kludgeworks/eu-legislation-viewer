// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.SequencedSet;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The acts between two versions, for each pair of versions that was asked.
 *
 * @param pairs the acts after the earlier version, up to and including the later version, in the
 *     order of the texts, by pair
 */
@ValueObject
public record ActsBetween(Map<Timeline.TwoVersions, SequencedSet<ActIdentifier>> pairs) {

  public ActsBetween {
    var copy = new HashMap<Timeline.TwoVersions, SequencedSet<ActIdentifier>>();
    pairs.forEach((pair, acts) ->
        copy.put(pair, Collections.unmodifiableSequencedSet(new LinkedHashSet<>(acts))));
    pairs = Map.copyOf(copy);
  }

  /**
   * Returns the acts between {@code from} and {@code to}, in the order of the texts.
   *
   * @throws IllegalArgumentException if the pair was not asked
   */
  public SequencedSet<ActIdentifier> between(Version from, Version to) {
    var found = pairs.get(new Timeline.TwoVersions(from, to));
    if (found == null) {
      throw new IllegalArgumentException(
          from.date() + " to " + to.date() + " is not one of the pairs that were asked");
    }
    return found;
  }
}
