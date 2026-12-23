// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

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
    @ValueObject
    record Facts(Version first, List<Version> withChanges) {
      Facts {
        withChanges = List.copyOf(withChanges);
      }
    }

    @Override
    public Version answer(TheLaterTextOfAnAmendingAct.Facts facts) {
      return facts.withChanges().isEmpty() ? facts.first() : facts.withChanges().getLast();
    }
  }

  /**
   * A comparison that is limited to the changes of one act does not say that a change does not
   * apply yet. The answer is the day on which the comparison finds the changes that do not apply
   * yet, or empty.
   */
  @Kludgement(group = RuleGroup.THE_CHANGES_OF_ONE_ACT, name = "one-act-has-no-day-of-the-law")
  static final class OneActHasNoDayOfTheLaw
      implements Rule<OneActHasNoDayOfTheLaw.Facts, Optional<LocalDate>> {

    /**
     * The facts that the rule reads.
     *
     * @param only the act that the comparison is limited to, or null
     * @param later the later day of the law that the address of the comparison gives
     */
    @ValueObject
    record Facts(@Nullable ActIdentifier only, LocalDate later) {}

    @Override
    public Optional<LocalDate> answer(OneActHasNoDayOfTheLaw.Facts facts) {
      return facts.only() == null ? Optional.of(facts.later()) : Optional.empty();
    }
  }
}
