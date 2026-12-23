// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies.EnactedDate;
import java.time.LocalDate;
import java.util.Objects;
import java.util.function.Supplier;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.Order;

/**
 * The rule point "what is a date with a publication anchor, checked against the enacted text". When
 * Cellar's stored day disagrees with the day of publication in the Official Journal plus the days
 * of Cellar's comment, only the enacted text settles it. Each case is a class here. The first case
 * that is true for the date gives the answer.
 */
@Kludgement(group = RuleGroup.WHEN_AN_ACT_APPLIES, name = "a-date-checked-against-the-text")
public interface ADateCheckedAgainstTheText
    extends Rule<ADateCheckedAgainstTheText.Facts, ActDate> {

  /**
   * The facts that the cases read.
   *
   * @param date the date as Cellar gives it
   * @param published the day of publication in the Official Journal, if known
   * @param enacted what the enacted text states about the date. Only a contradicted date reads it.
   */
  @ValueObject
  record Facts(ActDate date, @Nullable LocalDate published, Supplier<EnactedDate> enacted) {

    /**
     * Returns whether the clause of the date counts from publication, and the day that it gives
     * ({@code published + days}) is not Cellar's stored day.
     */
    boolean contradicted() {
      if (date.date() == null
          || date.clause().from() != ActDate.Anchor.PUBLICATION
          || published == null) {
        return false;
      }
      return !date.date().equals(fromClause());
    }

    /** Returns Cellar's stored day. Only for a contradicted date. */
    LocalDate stored() {
      return Objects.requireNonNull(date.date());
    }

    /** Returns the day that the clause gives: publication plus its days. */
    LocalDate fromClause() {
      var days = date.clause().days() == null ? 0 : date.clause().days();
      return Objects.requireNonNull(published).plusDays(days);
    }

    /** Returns the day that the enacted text gives, or no day if the text gives none. */
    @Nullable LocalDate fromText() {
      return switch (enacted.get()) {
        case EnactedDate.OnPublication(int days) ->
            Objects.requireNonNull(published).plusDays(days);
        case EnactedDate.Fixed(LocalDate day) -> day;
        case null, default -> null;
      };
    }
  }

  /** If the text agrees with Cellar's stored date, Cellar's date stays. */
  @Order(10)
  final class TextAgreesWithCellar implements ADateCheckedAgainstTheText {
    @Override
    public boolean supports(Facts facts) {
      return facts.contradicted() && facts.stored().equals(facts.fromText());
    }

    @Override
    public ActDate answer(Facts facts) {
      return facts.date().resolved(facts.stored(), ActDate.Source.CELLAR);
    }
  }

  /**
   * If the text gives a number of days after publication that agrees with the clause, the date
   * comes from the clause and the Journal.
   */
  @Order(20)
  final class TextAgreesWithTheClause implements ADateCheckedAgainstTheText {
    @Override
    public boolean supports(Facts facts) {
      return facts.contradicted()
          && facts.enacted().get() instanceof EnactedDate.OnPublication
          && facts.fromClause().equals(facts.fromText());
    }

    @Override
    public ActDate answer(Facts facts) {
      return facts.date().resolved(facts.fromClause(), ActDate.Source.CLAUSE_AND_JOURNAL);
    }
  }

  /** If the text names a different date or offset, the date comes from the text. */
  @Order(30)
  final class TextNamesADifferentDay implements ADateCheckedAgainstTheText {
    @Override
    public boolean supports(Facts facts) {
      return facts.contradicted() && facts.fromText() != null;
    }

    @Override
    public ActDate answer(Facts facts) {
      return facts.date().resolved(facts.fromText(), ActDate.Source.TEXT);
    }
  }

  /**
   * If no rule of the text matches or no text is available, Cellar's date stays and is marked as
   * not confirmed.
   */
  @Order(40)
  final class NotConfirmed implements ADateCheckedAgainstTheText {
    @Override
    public boolean supports(Facts facts) {
      return facts.contradicted();
    }

    @Override
    public ActDate answer(Facts facts) {
      return facts.date().resolved(facts.stored(), ActDate.Source.NOT_CONFIRMED);
    }
  }

  /** Else the clause does not contradict Cellar's stored day, and the date stays. */
  @Order(50)
  final class TheDateStays implements ADateCheckedAgainstTheText {
    @Override
    public ActDate answer(Facts facts) {
      return facts.date();
    }
  }
}
