// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.LegalState;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.Stands;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;

/**
 * One amending act in the history of an act, on a day, as the rules give it: how it stands, when it
 * applies, and each of its changes with its state. {@link Histories#amending} gives it. The page of
 * the amending act puts it into words, and applies no rule.
 *
 * @param amending the act that amends the act
 * @param day the day
 * @param today today, for the tense of the words and the links
 * @param latest the tags of the latest text of the act that is built: the changes have its order.
 *     Null if no text is built.
 * @param texts the two texts that show the wording of the changes: the first text of the amending
 *     act and the text before it. Null if no version includes the amending act, or if one of the
 *     two texts is not built.
 * @param stands how the amending act stands on the day
 * @param applying when the amending act applies, as its dates tell. Null if Cellar has no dates of
 *     it.
 * @param changes its changes to the text in the language, in the order of the latest text that is
 *     built, else in the order of the data
 * @param parts the changes by the day from which they apply, in the order of the days. The changes
 *     with no such day are last.
 * @param otherActs the other acts that the first text of the amending act includes
 * @param corrigenda the corrigenda of the amending act that correct the text in the language
 * @param overTime what the rules tell of the act for each day. It has the act, and the language of
 *     the text whose changes count.
 */
public record AmendingHistory(
    ActIdentifier amending,
    LocalDate day,
    LocalDate today,
    @Nullable TextTags latest,
    @Nullable TwoTexts texts,
    Stands stands,
    @Nullable Applying applying,
    List<Change> changes,
    List<Part> parts,
    List<ActIdentifier> otherActs,
    List<History.Corrigendum> corrigenda,
    ActOverTime overTime) {

  public AmendingHistory {
    changes = List.copyOf(changes);
    parts = List.copyOf(parts);
    otherActs = List.copyOf(otherActs);
    corrigenda = List.copyOf(corrigenda);
  }

  /** Returns the act. */
  public Act act() {
    return overTime.act();
  }

  /** Returns the language of the text whose changes count. */
  public Language language() {
    return overTime.language();
  }

  /**
   * The two texts that show the wording of the changes of an amending act, with their tags. They
   * start at the text before the first text of the amending act and end at its first text.
   *
   * @param earlier the version before the first text of the act
   * @param later the first text of the act: the first version that includes it
   * @param before the tags of the text of {@code earlier}
   * @param after the tags of the text of {@code later}
   */
  public record TwoTexts(Version earlier, Version later, TextTags before, TextTags after) {}

  /**
   * One change of the amending act, on the day.
   *
   * @param change the change
   * @param appliesFrom the day from which it applies. Null if the data does not give one day.
   * @param state its state on the day
   * @param occurrences the occurrences of the two texts that are the change. Empty if the two texts
   *     are not built.
   */
  public record Change(
      Amendment change,
      @Nullable LocalDate appliesFrom,
      LegalState state,
      List<String> occurrences) {
    public Change {
      occurrences = List.copyOf(occurrences);
    }
  }

  /**
   * The changes that apply from one day.
   *
   * @param from the day. Null for the changes for which the data does not give one day.
   * @param changes how many changes apply from it
   * @param state the state on the day of a change that applies from {@code from}. Null if {@code
   *     from} is null.
   */
  public record Part(@Nullable LocalDate from, int changes, @Nullable LegalState state) {}

  /**
   * Returns {@code amending} in the history of {@code act} on {@code day}.
   *
   * @param built the tags of the texts of the act in {@code language} that are built
   */
  public static AmendingHistory of(
      Act act,
      ActIdentifier amending,
      Language language,
      LocalDate day,
      LocalDate today,
      Map<Version, TextTags> built) {
    var history = CatalogueRuleBook.seam(TheHistory.class);
    var latest = TheHistoryOfAnAct.latestBuiltText(act, language, built).orElse(null);
    var included = act.timeline(language).map(timeline -> Inclusions.of(timeline, built));
    var shown =
        included.flatMap(each -> history.firstTextOf(amending, each, each.timeline().versions()));
    var texts = shown.flatMap(pair -> texts(pair, built)).orElse(null);
    var dated = DatedAct.of(act, amending);
    var changes =
        history.changesOf(act, amending, language, latest).stream()
            .map(change -> change(act, dated, change, day, texts))
            .toList();
    return new AmendingHistory(
        amending,
        day,
        today,
        latest,
        texts,
        CatalogueRuleBook.seam(DatesOfAnAct.class)
            .amending(act, amending, language)
            .stands()
            .on(day),
        dated.applying(Set.of()).orElse(null),
        changes,
        parts(dated, changes, day),
        TheHistoryOfAnAct.otherActsOfItsVersion(
            amending,
            shown.flatMap(pair -> included.map(each -> each.of(pair.first()))).orElseGet(List::of)),
        history.corrigendaOf(act, amending, language).stream()
            .map(each ->
                new History.Corrigendum(
                    each,
                    History.Reference.of(act, each, language),
                    history.changesOf(act, each, language, null)))
            .toList(),
        history.of(act, language));
  }

  private static Change change(
      Act act, DatedAct dated, Amendment change, LocalDate day, @Nullable TwoTexts texts) {
    var days = ActDates.days(change);
    return new Change(
        change,
        act.dates().changeAppliesFrom(dated.id(), days).orElse(null),
        dated.state(days).on(day),
        texts == null
            ? List.of()
            : TheHistoryOfAnAct.occurrencesOfAChange(
                place(change, texts.after()), place(change, texts.before())));
  }

  /** Returns the place of {@code change} in {@code text} ({@link PlacesOfAText#place}), or null. */
  private static Location.@Nullable Found place(Amendment change, TextTags text) {
    return CatalogueRuleBook.seam(PlacesOfAText.class)
        .place(change, TextOccurrences.of(text.eIds()), text)
        .orElse(null);
  }

  private static List<Part> parts(DatedAct dated, List<Change> changes, LocalDate day) {
    var counts =
        new TreeMap<Optional<LocalDate>, Integer>(
            Comparator.comparing((Optional<LocalDate> each) -> each.orElse(LocalDate.MAX)));
    changes.forEach(
        change -> counts.merge(Optional.ofNullable(change.appliesFrom()), 1, Integer::sum));
    return counts.entrySet().stream()
        .map(each ->
            new Part(
                each.getKey().orElse(null),
                each.getValue(),
                each.getKey().map(from -> dated.state(Set.of(from)).on(day)).orElse(null)))
        .toList();
  }

  private static Optional<TwoTexts> texts(
      ActOverTime.AmendmentStart pair, Map<Version, TextTags> built) {
    var earlier = pair.earlier();
    return earlier == null
        ? Optional.empty()
        : Optional.ofNullable(built.get(earlier))
            .flatMap(before ->
                Optional.ofNullable(built.get(pair.first()))
                    .map(after -> new TwoTexts(earlier, pair.first(), before, after)));
  }
}
