// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies.EnactedDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * What is a date with a publication anchor, checked against the enacted text. When Cellar's stored
 * day disagrees with the day of publication in the Official Journal plus the days of Cellar's
 * comment, only the enacted text settles it. The answer is empty if the clause does not contradict
 * Cellar's stored day: the date stays.
 *
 * @param date the date as Cellar gives it
 * @param published the day of publication in the Official Journal, if known
 * @param enacted what the enacted text states about the date. Only a contradicted date reads it.
 */
public record ADateCheckedAgainstTheText(
    ActDate date, @Nullable LocalDate published, Supplier<EnactedDate> enacted)
    implements Rule<Optional<ActDate>> {

  @Override
  public Optional<ActDate> answer() {
    var stored = date.date();
    if (stored == null || date.clause().from() != ActDate.Anchor.PUBLICATION || published == null) {
      return Optional.empty();
    }
    var fromClause = fromClause();
    if (stored.equals(fromClause)) {
      return Optional.empty();
    }
    var fromText = fromText();
    if (stored.equals(fromText)) {
      return Optional.of(date.resolved(stored, ActDate.Source.CELLAR));
    }
    if (enacted.get() instanceof EnactedDate.OnPublication && fromClause.equals(fromText)) {
      return Optional.of(date.resolved(fromClause, ActDate.Source.CLAUSE_AND_JOURNAL));
    }
    if (fromText != null) {
      return Optional.of(date.resolved(fromText, ActDate.Source.TEXT));
    }
    return Optional.of(date.resolved(stored, ActDate.Source.NOT_CONFIRMED));
  }

  /** Returns the day that the clause gives: publication plus its days. */
  private LocalDate fromClause() {
    var days = date.clause().days() == null ? 0 : date.clause().days();
    return Objects.requireNonNull(published).plusDays(days);
  }

  /** Returns the day that the enacted text gives, or no day if the text gives none. */
  private @Nullable LocalDate fromText() {
    return switch (enacted.get()) {
      case EnactedDate.OnPublication(int days) -> Objects.requireNonNull(published).plusDays(days);
      case EnactedDate.Fixed(LocalDate day) -> day;
      case null, default -> null;
    };
  }
}
