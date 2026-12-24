// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.core.annotation.Order;

/**
 * The Differences view places each occurrence of the later text once, in the order of the text. The
 * answer is how the view places the occurrence. The first rule that applies gives the answer.
 */
@Kludgement(group = RuleGroup.WHAT_THE_PAGE_SHOWS, name = "each-occurrence-one-time")
interface EachOccurrenceOneTime
    extends Rule<EachOccurrenceOneTime.Facts, EachOccurrenceOneTime.Placed> {

  /**
   * What the rule reads of an occurrence.
   *
   * @param isADifference whether the occurrence itself is a difference
   * @param holdsDifferences whether an occurrence in it is a difference
   */
  @ValueObject
  record Facts(boolean isADifference, boolean holdsDifferences) {}

  /** How the Differences view places an occurrence of the later text. */
  enum Placed {
    /** As a difference. */
    DIFFERENCE,
    /** As the opening of an occurrence that holds differences. */
    OPENING,
    /** Among the occurrences that are the same in both texts, which a fold holds. */
    IN_A_FOLD
  }

  /** An occurrence that is a difference is placed as a difference. */
  @Order(10)
  final class AnOccurrenceThatIsADifference implements EachOccurrenceOneTime {
    @Override
    public boolean supports(Facts facts) {
      return facts.isADifference();
    }

    @Override
    public Placed answer(Facts facts) {
      return Placed.DIFFERENCE;
    }
  }

  /**
   * Else an occurrence that holds differences is placed as the opening of an occurrence that holds
   * differences.
   */
  @Order(20)
  final class AnOccurrenceThatHoldsDifferences implements EachOccurrenceOneTime {
    @Override
    public boolean supports(Facts facts) {
      return facts.holdsDifferences();
    }

    @Override
    public Placed answer(Facts facts) {
      return Placed.OPENING;
    }
  }

  /**
   * Else the occurrence is among the occurrences that are the same in the two texts, which a fold
   * holds.
   */
  @Order(30)
  final class AnOccurrenceThatIsTheSame implements EachOccurrenceOneTime {
    @Override
    public Placed answer(Facts facts) {
      return Placed.IN_A_FOLD;
    }
  }
}
