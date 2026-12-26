// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;

/**
 * The Differences view places each occurrence of the later text once, in the order of the text. The
 * answer is how the view places the occurrence. The first case that applies gives the answer.
 *
 * @param isADifference whether the occurrence itself is a difference
 * @param holdsDifferences whether an occurrence in it is a difference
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
    // An occurrence that is a difference is placed as a difference.
    if (isADifference) {
      return Placed.DIFFERENCE;
    }
    // Else an occurrence that holds differences is placed as the opening of an occurrence that
    // holds differences.
    if (holdsDifferences) {
      return Placed.OPENING;
    }
    // Else the occurrence is among the occurrences that are the same in the two texts, which a
    // fold holds.
    return Placed.IN_A_FOLD;
  }
}
