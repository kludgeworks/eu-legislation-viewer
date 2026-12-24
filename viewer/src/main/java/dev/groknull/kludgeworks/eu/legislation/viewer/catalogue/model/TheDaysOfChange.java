// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.Order;

/**
 * The rule point "on which days does an amending act change the act". Each case of the rule is a
 * class here, one for each kind of {@link Applying}. The first case that is true gives the answer.
 */
@Kludgement(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-days-of-change")
public interface TheDaysOfChange extends Rule<TheDaysOfChange.Facts, List<LocalDate>> {

  /**
   * The facts that the rules read.
   *
   * @param applying when the amending act applies, as its dates tell. Null if Cellar has no dates
   *     of it.
   */
  @ValueObject
  record Facts(@Nullable Applying applying) {}

  /** An act that applies from one day changes the act on that day. */
  @Order(10)
  final class AppliesFromOneDay implements TheDaysOfChange {
    @Override
    public boolean supports(Facts facts) {
      return facts.applying() instanceof Applying.From;
    }

    @Override
    public List<LocalDate> answer(Facts facts) {
      return List.of(((Applying.From) Objects.requireNonNull(facts.applying())).day());
    }
  }

  /**
   * An act that applies from more than one day changes the act on each day from which a part of it
   * applies. Its entry into force is such a day only if it is the first day from which a part
   * applies.
   */
  @Order(20)
  final class AppliesFromMoreThanOneDay implements TheDaysOfChange {
    @Override
    public boolean supports(Facts facts) {
      return facts.applying() instanceof Applying.FromMoreThanOneDay;
    }

    @Override
    public List<LocalDate> answer(Facts facts) {
      var parts = (Applying.FromMoreThanOneDay) Objects.requireNonNull(facts.applying());
      return parts.starts().stream()
          .filter(start -> !start.entryIntoForce() || start.day().equals(parts.first()))
          .map(Applying.Start::day)
          .toList();
    }
  }

  /**
   * An act in force changes the act on the day of its entry into force if Cellar does not tell from
   * when it applies.
   */
  @Order(30)
  final class InForce implements TheDaysOfChange {
    @Override
    public boolean supports(Facts facts) {
      return facts.applying() instanceof Applying.InForce;
    }

    @Override
    public List<LocalDate> answer(Facts facts) {
      return List.of(((Applying.InForce) Objects.requireNonNull(facts.applying())).day());
    }
  }

  /**
   * Else the act applies from a day that Cellar does not know, or Cellar has no dates of it: it
   * changes the act on no day.
   */
  @Order(40)
  final class OnNoDay implements TheDaysOfChange {
    @Override
    public List<LocalDate> answer(Facts facts) {
      return List.of();
    }
  }
}
