// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The histories of acts for the API, with the rules of history and the state on a day applied.
 *
 * <p>Each method gets the act without waiting for the Publications Office: it throws {@link
 * NotCatalogued} if the viewer looks the act up, and {@link NoSuchAct} if no act has the
 * identifier.
 */
public interface Histories {

  /** Returns the history of the act with the CELEX number {@code act} on {@code day}. */
  History of(ActIdentifier act, Language language, LocalDate day);

  /**
   * Returns the history of the act with the CELEX number {@code act} of the two days {@code from}
   * and {@code to}, in their order. If the two days are the same day, it is the history on that
   * day.
   */
  History between(ActIdentifier act, Language language, LocalDate from, LocalDate to);

  /**
   * Returns what the rules tell of the act with the CELEX number {@code act} for each day, by its
   * changes to the text in {@code language}. The history on one day is read from it.
   */
  ActOverTime overTime(ActIdentifier act, Language language);

  /** Returns what the rules tell of {@code act} for each day, in {@code language}. */
  ActOverTime overTime(Act act, Language language);

  /**
   * Returns the history of the provision {@code provision} of the text of the act with the CELEX
   * number {@code act} on {@code day}. Returns empty if the text of that day does not have the
   * provision or is not built.
   */
  Optional<ProvisionOnADay> provision(
      ActIdentifier act, Language language, LocalDate day, ProvisionId provision);

  /**
   * Returns what the comparison of the texts of {@code from} and {@code to} covers.
   *
   * @param occurrence the eId of the provision that the comparison is limited to, or null
   * @param toDay the later day of the comparison
   */
  ComparedDays compared(
      ActOverTime overTime,
      Version from,
      Version to,
      @Nullable String occurrence,
      LocalDate toDay,
      Map<Version, TextTags> texts);

  /**
   * Returns {@code amending} in the history of the act with the CELEX number {@code act}, on {@code
   * day}. Returns empty if {@code amending} is not an amending act of the act in {@code language}.
   */
  Optional<AmendingHistory> amending(
      ActIdentifier act, ActIdentifier amending, Language language, LocalDate day);
}
