// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.rules.BusinessRule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.LegalState;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.Stands;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * What the rules tell of an act, for each day: the states of the act itself, its amending acts with
 * how each stands, and its corrigenda. It does not depend on the day that a reader asks for, so it
 * is worked out one time for an act and a language ({@link #of}). The history on a day is read from
 * it ({@link #on}).
 *
 * @param act the act
 * @param language the language of the text whose changes count
 * @param state the states of the act itself, with the days of each
 * @param amendingActs each amending act of the act, oldest first
 * @param corrigenda the corrigenda of the act that correct the text in the language
 * @param daysOfChange the days on which an amending act changes the act, each with its amending
 *     acts
 */
public record ActOverTime(
    Act act,
    Language language,
    Periods<LegalState> state,
    List<Amending> amendingActs,
    List<History.Corrigendum> corrigenda,
    SortedMap<LocalDate, List<ActIdentifier>> daysOfChange) {

  public ActOverTime {
    amendingActs = List.copyOf(amendingActs);
    corrigenda = List.copyOf(corrigenda);
    daysOfChange = Collections.unmodifiableSortedMap(new TreeMap<>(daysOfChange));
  }

  /**
   * Returns when {@code each} applies, as its dates tell: the act itself, an act that amends it, or
   * an act that one of its versions integrates. Empty if Cellar has no dates of it.
   */
  public Optional<Applying> applying(ActIdentifier each) {
    return DatedAct.of(act, each).applying(Set.of());
  }

  /**
   * An amending act, for each day.
   *
   * @param act the amending act
   * @param reference how it is cited and where it was published
   * @param stands how it stands, with the days on which it stands so
   * @param applying when it applies, as its dates tell. Null if Cellar has no dates of it.
   * @param changes its changes to the text in the language
   */
  public record Amending(
      ActIdentifier act,
      History.Reference reference,
      Periods<Stands> stands,
      @Nullable Applying applying,
      List<Amendment> changes) {
    public Amending {
      changes = List.copyOf(changes);
    }

    /** Returns the amending act as it stands on {@code day}. */
    public History.AmendingAct on(LocalDate day) {
      return new History.AmendingAct(act, reference, stands.on(day), applying, changes);
    }
  }

  /**
   * Works out what the rules tell of {@code act}, by its changes to the text in {@code language}.
   * It applies the rules in order, each one time for each act and each change:
   *
   * <ol>
   *   <li>What the dates of the act, and of each amending act, tell ({@link DatedAct}).
   *   <li>The states of the act itself.
   *   <li>The amending acts, in order, each with its changes.
   *   <li>The states of each change, and from them how its amending act stands.
   *   <li>The corrigenda.
   *   <li>The days of change.
   * </ol>
   */
  public static ActOverTime of(Act act, Language language) {
    var state = DatedAct.of(act, act.id()).state(act);
    var amendingActs =
        amendingActsOf(act, language).stream().map(each -> amending(act, each, language)).toList();
    var corrigenda =
        corrigendaOf(act, act.id(), language).stream()
            .map(each ->
                new History.Corrigendum(
                    each,
                    History.Reference.of(act, each, language),
                    changesOf(act, each, language, null)))
            .toList();
    return new ActOverTime(
        act,
        language,
        state,
        amendingActs,
        corrigenda,
        TheHistoryOfAnAct.daysOfChange(amendingActs));
  }

  /** Returns the amending acts of {@code act}, in their order: the oldest is first. */
  public static List<ActIdentifier> amendingActsOf(Act act, Language language) {
    return TheHistoryOfAnAct.amendingActs(
            act.id(), act.versions(language), act.timeline().versions(), act.amendments(), language)
        .stream()
        .sorted(TheHistoryOfAnAct.orderOfTheAmendingActs(act))
        .toList();
  }

  /**
   * Returns the corrigenda of {@code corrected} in {@code language} ({@link
   * TheHistoryOfAnAct#corrigendaOfAnAct}), from what {@code act} holds.
   */
  public static List<ActIdentifier> corrigendaOf(
      Act act, ActIdentifier corrected, Language language) {
    var named = new LinkedHashSet<ActIdentifier>();
    var inTheLanguage = act.versions(language);
    var versions = inTheLanguage.isEmpty() ? act.timeline().versions() : inTheLanguage;
    versions.forEach(each -> named.addAll(each.integrates()));
    act.amendments().forEach(each -> named.add(each.act()));
    return TheHistoryOfAnAct.corrigendaOfAnAct(
        corrected, named, act.amendments(), act.publications(), language);
  }

  /**
   * Returns the changes of {@code amending} in {@code language} ({@link
   * TheHistoryOfAnAct#changesOfAnAmendingAct}), from what {@code act} holds. It gives the rule the
   * place of each change of {@code amending} in {@code latest} ({@link Act#place}), and the
   * occurrence that holds the place ({@link Places#aPlaceTheTextDoesNotHave}).
   *
   * @param latest the tags of the latest text that is built ({@link
   *     TheHistoryOfAnAct#latestBuiltText}). Null if no text is built.
   */
  public static List<Amendment> changesOf(
      Act act, ActIdentifier amending, Language language, @Nullable TextTags latest) {
    if (latest == null) {
      return TheHistoryOfAnAct.changesOfAnAmendingAct(
          act.amendments(), amending, language, List.of(), Map.of(), Map.of());
    }
    var occurrences = TextOccurrences.of(latest.eIds());
    var places = new HashMap<Amendment, Location.Found>();
    var holders = new HashMap<Amendment, Location.Found>();
    for (var amendment : act.amendments()) {
      if (amendment.act().equals(amending)) {
        Act.place(amendment, occurrences, latest)
            .ifPresent(found -> places.putIfAbsent(amendment, found));
        Places.aPlaceTheTextDoesNotHave(amendment.location(), occurrences)
            .ifPresent(found -> holders.putIfAbsent(amendment, found));
      }
    }
    return TheHistoryOfAnAct.changesOfAnAmendingAct(
        act.amendments(), amending, language, latest.eIds(), places, holders);
  }

  /** The first text that includes an act, its earlier text, and the facts that give them. */
  public record AmendmentStart(
      @Nullable Version earlier, Version first, List<Version> versions, Set<Version> including) {}

  /** The earlier and first texts of an amending act, and its later text. */
  public record AmendmentRange(AmendmentStart start, Version later) {}

  /** Gathers which versions include the act and asks the rule for its first and earlier texts. */
  public static Optional<AmendmentStart> firstTextOf(
      ActIdentifier selected, Inclusions included, List<Version> versions) {
    var including =
        versions.stream()
            .filter(version -> included.includes(version, selected))
            .collect(Collectors.toUnmodifiableSet());
    return twoTextsOfAnAmendingAct(List.copyOf(versions), including, List.of())
        .map(AmendmentRange::start);
  }

  /** Returns the texts of an amending act from the versions, in date order. */
  @BusinessRule(
      group = RuleGroup.THE_CHANGES_OF_ONE_ACT,
      name = "two-texts-of-an-amending-act",
      revision = 3)
  public static Optional<AmendmentRange> twoTextsOfAnAmendingAct(
      List<Version> versions, Set<Version> including, List<Version> withChanges) {
    for (int i = 0; i < versions.size(); i++) {
      var version = versions.get(i);
      if (including.contains(version)) {
        var earlier = i == 0 ? null : versions.get(i - 1);
        var later = withChanges.isEmpty() ? version : withChanges.getLast();
        return Optional.of(
            new AmendmentRange(new AmendmentStart(earlier, version, versions, including), later));
      }
    }
    return Optional.empty();
  }

  /** Works out {@code amending}, an act that amends {@code act}, for each day. */
  public static Amending amending(Act act, ActIdentifier amending, Language language) {
    var dated = DatedAct.of(act, amending);
    var changes = changesOf(act, amending, language, null);
    var states = changes.stream().map(change -> dated.state(ActDates.days(change))).toList();
    return new Amending(
        amending,
        History.Reference.of(act, amending, language),
        TheStateOnADay.howAnAmendingActStands(states, dated.state(Set.of())),
        dated.applying(Set.of()).orElse(null),
        changes);
  }

  /**
   * Returns the history of the act on {@code day}. It applies no rule: it only reads.
   *
   * @param today today, for the tense of the words and the links
   */
  public History on(LocalDate day, LocalDate today) {
    var on = state.on(day);
    return new History(
        act,
        History.Reference.of(act, act.id(), language),
        language,
        day,
        null,
        today,
        on,
        on instanceof LegalState.NoLongerInForce ended
            ? ended.repealedBy().stream()
                .map(each -> History.Reference.of(act, each, language))
                .toList()
            : List.of(),
        act.dates().datesOf(act.id()),
        act.dates().unknownDays(),
        amendingActs.stream().map(each -> each.on(day)).toList(),
        null,
        corrigenda,
        this);
  }
}
