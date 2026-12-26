// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;

/**
 * The Differences view places each occurrence of the later text once, in the order of the text. The
 * answer is how the view places the occurrence. The first case that applies gives the answer.
 */
record EachOccurrenceOneTime(boolean isADifference, boolean holdsDifferences)
    implements Rule<EachOccurrenceOneTime.Placed> {

  /** How the Differences view places an occurrence of the later text. */
  enum Placed {
    /** As a difference. */
    DIFFERENCE,
    /** As the opening of an occurrence that holds differences. */
    OPENING,
    /** Among the occurrences that are the same in both texts, which a fold holds. */
    IN_A_FOLD
  }

  @Override
  public Placed answer() {
    if (isADifference) {
      return Placed.DIFFERENCE;
    }
    if (holdsDifferences) {
      return Placed.OPENING;
    }
    return Placed.IN_A_FOLD;
  }
}
