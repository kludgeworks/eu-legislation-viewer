// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import java.util.List;

/**
 * Rules of the feature "The changes of one act" that are alone at their question. {@link
 * TheChangesOfAnAct} asks them. The rules of the changes at a place are {@link TheChangesAtAPlace}.
 */
final class TheChangesOfOneAct {

  private TheChangesOfOneAct() {}

  /**
   * The later text of an amending act is the last text with a difference that the act made since
   * the text before. If no such text follows the first text, the first text is the later text.
   */
  @Kludgement(group = RuleGroup.THE_CHANGES_OF_ONE_ACT, name = "the-later-text-of-an-amending-act")
  static final class TheLaterTextOfAnAmendingAct
      implements Rule<TheLaterTextOfAnAmendingAct.Facts, Version> {

    /**
     * The facts that the rule reads.
     *
     * @param first the first text of the amending act
     * @param withChanges the texts after the first text with a difference that the act made since
     *     the text before, in date order
     */
    record Facts(Version first, List<Version> withChanges) {
      Facts {
        withChanges = List.copyOf(withChanges);
      }
    }

    @Override
    public Version answer(Facts facts) {
      return facts.withChanges().isEmpty() ? facts.first() : facts.withChanges().getLast();
    }
  }
}
