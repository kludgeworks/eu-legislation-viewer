// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionHistory;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.Order;

/**
 * The rule point "which days give the state of a change in the history of a provision". Each case
 * of the rule is a class here. The first case that is true gives the answer: the days that Cellar
 * gives for places. With no day, the change has the state of its act as a whole.
 */
@Kludgement(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-days-of-a-change-of-a-provision")
public interface TheDaysOfAChangeOfAProvision
    extends Rule<TheDaysOfAChangeOfAProvision.Facts, Set<LocalDate>> {

  /**
   * One entry of the history of a provision ({@link ProvisionHistory}).
   *
   * @param change a change that Cellar annotates. Null for a deletion or a tag.
   * @param deletion an act that deleted a deleted provision that the text keeps, with no change at
   *     it. Null for a change or a tag.
   */
  @ValueObject
  record Facts(@Nullable Amendment change, ProvisionHistory.@Nullable Deletion deletion) {}

  /** A change that Cellar annotates: the days that Cellar gives for its place. */
  @Order(10)
  final class AChangeThatCellarAnnotates implements TheDaysOfAChangeOfAProvision {
    @Override
    public boolean supports(Facts facts) {
      return facts.change() != null;
    }

    @Override
    public Set<LocalDate> answer(Facts facts) {
      return ActDates.days(Objects.requireNonNull(facts.change()));
    }
  }

  /**
   * A deletion that Cellar does not annotate at the deleted provision: the days that Cellar gives
   * for the changes of its act at the provisions that hold it.
   */
  @Order(20)
  final class ADeletionThatCellarDoesNotAnnotate implements TheDaysOfAChangeOfAProvision {
    @Override
    public boolean supports(Facts facts) {
      return facts.deletion() != null;
    }

    @Override
    public Set<LocalDate> answer(Facts facts) {
      return Objects.requireNonNull(facts.deletion()).around().stream()
          .flatMap(change -> ActDates.days(change).stream())
          .collect(Collectors.toUnmodifiableSet());
    }
  }

  /** An act that the text tags the provision with, and that has no change there: no day. */
  @Order(30)
  final class AnActThatTheTextTags implements TheDaysOfAChangeOfAProvision {
    @Override
    public Set<LocalDate> answer(Facts facts) {
      return Set.of();
    }
  }
}
