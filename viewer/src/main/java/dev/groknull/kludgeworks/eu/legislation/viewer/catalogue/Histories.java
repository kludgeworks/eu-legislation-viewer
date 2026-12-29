// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The histories of acts. A page and the API ask here, and only here, for what they show of the
 * history of an act: they give what the request has, and put the answer into their own form. The
 * answer applies the rules of the state on a day and of the history.
 *
 * <p>Each method gets the act without waiting for the Publications Office: it throws {@link
 * NotCatalogued} if the viewer looks the act up, and {@link NoSuchAct} if no act has the
 * identifier.
 */
public interface Histories {

  /**
   * Returns the history of the act that {@code act} names, by its changes to the text in {@code
   * language}. The history is on the day {@code on}, or on today if the reader gives no day. If the
   * reader gives two days that are not the same, {@code from} and {@code to}, the history is of
   * these two days, in their order.
   */
  History of(
      Eli act,
      Language language,
      @Nullable LocalDate on,
      @Nullable LocalDate from,
      @Nullable LocalDate to);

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
   * Returns the history of the provision {@code provision} of the text of {@code act} on {@code
   * day}, in {@code language}, on that day. Empty on a day before the act, if the text is not
   * built, or if it does not have the provision.
   */
  Optional<ProvisionOnADay> provision(
      Act act, Language language, LocalDate day, ProvisionId provision);

  /**
   * Returns the history of the provision {@code provision} of the text of the act with the CELEX
   * number {@code act} on {@code day}, as {@link #provision(Act, Language, LocalDate, ProvisionId)}
   * does.
   */
  Optional<ProvisionOnADay> provision(
      ActIdentifier act, Language language, LocalDate day, ProvisionId provision);

  /**
   * Returns the provisions of the text of {@code reading} that have a link to their history. Empty
   * if the text is not built.
   */
  List<ProvisionId> provisionsWithALink(
      ActOverTime overTime, Version reading, Map<Version, TextTags> texts);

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
   * Returns {@code amending} in the history of the act that {@code act} names, on the day {@code
   * on}, or on today if the reader gives no day. Returns empty if {@code amending} is not an
   * amending act of the act in {@code language}.
   */
  Optional<AmendingHistory> amending(
      Eli act, ActIdentifier amending, Language language, @Nullable LocalDate on);

  /**
   * Returns {@code amending} in the history of the act with the CELEX number {@code act}, on {@code
   * day}. Returns empty if {@code amending} is not an amending act of the act in {@code language}.
   */
  Optional<AmendingHistory> amending(
      ActIdentifier act, ActIdentifier amending, Language language, LocalDate day);

  /**
   * Returns Cellar's amendments of {@code act} between the versions {@code from} and {@code to},
   * placed at the occurrences of their texts.
   *
   * @param earlier the tags of the text of {@code from}
   * @param later the tags of the text of {@code to}
   */
  Amended amended(
      Act act, Version from, Version to, TextTags earlier, TextTags later, Language language);

  /** Returns how {@code act} and an answer in {@code language} cite its acts and {@code more}. */
  CitedActs cited(Act act, Language language, Collection<ActIdentifier> more);

  /**
   * Returns the two versions of a comparison of {@code act} in {@code language} between the days
   * {@code from} and {@code to}. Empty if the days are not the first days of two versions of the
   * act in the language, in order, or if {@code only} is not an act between them that has a first
   * text.
   *
   * @param only the CELEX number of the act that the comparison is limited to, or null
   * @param texts the tags of the texts in {@code language} that are built, by version
   */
  Optional<VersionsCompared> versions(
      Act act,
      Language language,
      LocalDate from,
      LocalDate to,
      @Nullable String only,
      Map<Version, TextTags> texts);

  /** Returns the acts between the two versions of each pair of {@code pairs}. */
  ActsBetween actsBetween(Inclusions included, Collection<Timeline.TwoVersions> pairs);

  /** Returns the amending acts of {@code act} in {@code language}, oldest first. */
  List<ActIdentifier> amendingActs(Act act, Language language);

  /**
   * Returns the corrigenda of {@code corrected} in {@code language}, from what {@code act} holds.
   */
  List<ActIdentifier> corrigenda(Act act, ActIdentifier corrected, Language language);

  /**
   * Returns the first text of {@code amending} among {@code versions}, and the text before it.
   * Empty if no version includes it.
   */
  Optional<ActOverTime.AmendmentStart> firstText(
      ActIdentifier amending, Inclusions included, List<Version> versions);

  /**
   * Returns the last amending act of {@code act} that a version in {@code language} includes, or
   * {@code act} itself if none. Find gives the text after it.
   *
   * @param texts the tags of the built texts in {@code language}, by version
   */
  ActIdentifier lastAmendingAct(Act act, Language language, Map<Version, TextTags> texts);

  /**
   * Returns the text after {@code selected} among the versions of {@code included}, and the text
   * before it: for {@code act} itself, its text as adopted, and for an amending act, its first
   * text. Empty if there is no such text.
   */
  Optional<ActOverTime.AmendmentStart> textAfter(
      Act act, ActIdentifier selected, Inclusions included);

  /**
   * Returns the acts that changed {@code provision} in the text of {@code reading}.
   *
   * @param texts the tags of the built texts in {@code language}, with the text of {@code reading}
   */
  ProvisionHistory provisionHistory(
      Act act,
      Language language,
      Version reading,
      ProvisionId provision,
      Map<Version, TextTags> texts);

  /**
   * Returns what a page gives for the history of {@code provision} in the text of {@code reading}.
   *
   * @param texts the tags of the built texts, including those of {@code reading}
   */
  HistoryLink historyLink(
      Act act,
      Language language,
      Version reading,
      ProvisionId provision,
      Map<Version, TextTags> texts);

  /**
   * Returns what the versions of {@code act} in {@code language} include.
   *
   * @param texts the tags of the built texts in {@code language}, by version
   * @throws IllegalArgumentException if no version of the act is in {@code language}
   */
  Inclusions inclusions(Act act, Language language, Map<Version, TextTags> texts);

  /**
   * Returns when {@code each}, the act itself or an act that amends it, applies at a place for
   * which Cellar gives {@code placeDays}. Empty if Cellar has no dates of it.
   *
   * @param placeDays the days that Cellar gives for the place. Empty for the act as a whole.
   */
  Optional<Applying> applying(Act act, ActIdentifier each, Set<LocalDate> placeDays);

  /**
   * Returns when {@code each} applies in {@code history}, from the days of all its changes and
   * deletions of the provision. Empty if Cellar has no dates of it.
   */
  Optional<Applying> applying(Act act, ActIdentifier each, ProvisionHistory history);

  /**
   * Returns the day from which the whole of {@code each} applies, the act itself or an act that
   * amends it.
   */
  WholeActDates wholeActDates(Act act, ActIdentifier each);

  /**
   * The day from which a whole act applies.
   *
   * @param from the day. Null if the data does not tell it.
   * @param clauses the date of that day, or the dates that are known without it: a placeholder, or
   *     the days of the Member States
   */
  @ValueObject
  record WholeActDates(@Nullable LocalDate from, List<ActDate> clauses) {
    public WholeActDates {
      clauses = List.copyOf(clauses);
    }
  }
}
