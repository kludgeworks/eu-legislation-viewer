// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import static java.util.function.Predicate.not;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.AmendingHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment.Role;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ComparedDays;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.HistoryLink;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LawOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LegalState;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Periods;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionOnADay;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextOccurrences;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.VersionsCompared;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistoryOfAnAct.TheAmendingActsBetweenTwoDays;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistoryOfAnAct.TheAmendingActsOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistoryOfAnAct.TheChangesOfAnAmendingAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistoryOfAnAct.TheCorrigendaOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistoryOfAnAct.TheFirstTextOfAnAmendingAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistoryOfAnAct.TheLastAmendingActInAText;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistoryOfAnAct.TheOccurrencesOfAChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistoryOfAnAct.TheOrderOfTheAmendingActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistoryOfAnAct.TheOtherActsOfItsVersion;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistoryOfAnAct.ThePartsOfAnAmendingAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistoryOfAnAct.TheTextOfTheActAsAdopted;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Asks the rules of the history of an act ({@link TheHistoryOfAnAct}, {@link TheDaysOfChange},
 * {@link CellarsAmendmentsThatCount} and {@link TheHistoryOfAProvision}) in order. It finds the
 * facts that the rules read and gives each answer to the facts of the next rule. It decides nothing
 * about the law.
 */
@Service
public class TheHistory {

  private final DatesOfAnAct dates;
  private final PlacesOfAText places;
  private final TheLawOfAnAct law;
  private final TheVersions versions;
  private final Citations citations;

  TheHistory(
      DatesOfAnAct dates,
      PlacesOfAText places,
      TheLawOfAnAct law,
      TheVersions versions,
      Citations citations) {
    this.dates = dates;
    this.places = places;
    this.law = law;
    this.versions = versions;
    this.citations = citations;
  }

  /**
   * Works out what the rules tell of {@code act}, by its changes to the text in {@code language}.
   * Each rule runs one time for each act and each change.
   */
  public ActOverTime of(Act act, Language language) {
    var state = dates.state(dates.of(act, act.id()), act);
    var amending =
        amendingActsOf(act, language).stream().map(each -> amending(act, each, language)).toList();
    var corrected =
        corrigendaOf(act, act.id(), language).stream()
            .map(each ->
                new History.Corrigendum(
                    each,
                    citations.reference(act, each, language),
                    changesOf(act, each, language, null)))
            .toList();
    var references = new LinkedHashMap<ActIdentifier, History.Reference>();
    references.put(act.id(), citations.reference(act, act.id(), language));
    state.periods().stream()
        .map(Periods.Period::value)
        .flatMap(value ->
            value instanceof LegalState.NoLongerInForce ended
                ? ended.repealedBy().stream()
                : Stream.empty())
        .forEach(each ->
            references.computeIfAbsent(each, key -> citations.reference(act, key, language)));
    var applying = new HashMap<ActIdentifier, Applying>();
    Stream.concat(Stream.of(act.id()), act.dates().amending().keySet().stream())
        .forEach(each ->
            dates
                .applying(dates.of(act, each), Set.of())
                .ifPresent(answer -> applying.put(each, answer)));
    return new ActOverTime(
        act, language, state, references, amending, corrected, daysOfChange(amending), applying);
  }

  /**
   * Returns {@code amending}, an act that amends {@code act}, for each day ({@link
   * DatesOfAnAct#amending}), with its changes to the text in {@code language}.
   */
  public ActOverTime.Amending amending(Act act, ActIdentifier amending, Language language) {
    return dates.amending(act, amending, language, changesOf(act, amending, language, null));
  }

  /**
   * Returns when {@code each}, the act itself or an act that amends it, applies at a place for
   * which Cellar gives {@code placeDays} ({@link DatesOfAnAct#applying}).
   */
  public Optional<Applying> applying(Act act, ActIdentifier each, Set<LocalDate> placeDays) {
    return dates.applying(dates.of(act, each), placeDays);
  }

  /**
   * Returns when {@code each} applies in {@code history}: at the days of each of its changes and
   * deletions there ({@link TheDaysOfAChangeOfAProvision}), together.
   */
  public Optional<Applying> applying(Act act, ActIdentifier each, ProvisionHistory history) {
    var days =
        Stream.concat(
                history.changes().stream()
                    .filter(change -> change.act().equals(each))
                    .map(change -> new TheDaysOfAChangeOfAProvision(change, null).answer()),
                history.deletions().stream()
                    .filter(deletion -> deletion.act().equals(each))
                    .map(deletion -> new TheDaysOfAChangeOfAProvision(null, deletion).answer()))
            .flatMap(Set::stream)
            .collect(Collectors.toUnmodifiableSet());
    return applying(act, each, days);
  }

  /**
   * Returns the day from which the whole of {@code each}, the act itself or an act that amends it,
   * applies ({@link WholeActAppliesFrom}), with its date, or the dates that are known without it.
   */
  public Histories.WholeActDates wholeActDates(Act act, ActIdentifier each) {
    return switch (dates.of(act, each).appliesFrom()) {
      case WhenAnActApplies.WholeAct.From(var date) ->
          new Histories.WholeActDates(date.date(), List.of(date));
      case WhenAnActApplies.WholeAct.NotKnown unknown ->
          new Histories.WholeActDates(null, unknown.dates());
    };
  }

  /** Returns the order of the amending acts of {@code act}: the oldest is first. */
  public Comparator<ActIdentifier> order(Act act) {
    return new TheOrderOfTheAmendingActs(act.publications()).answer();
  }

  /** Returns the amending acts of {@code act}, in their order: the oldest is first. */
  public List<ActIdentifier> amendingActsOf(Act act, Language language) {
    return new TheAmendingActsOfAnAct(
            act.id(),
            versions.versions(act, language),
            act.timeline().versions(),
            act.amendments(),
            language)
        .answer().stream().sorted(order(act)).toList();
  }

  /**
   * Returns the corrigenda of {@code corrected} in {@code language}, from what {@code act} holds.
   */
  public List<ActIdentifier> corrigendaOf(Act act, ActIdentifier corrected, Language language) {
    return new TheCorrigendaOfAnAct(
            corrected,
            versions.versions(act, language),
            act.timeline().versions(),
            act.amendments(),
            act.publications(),
            language)
        .answer();
  }

  /**
   * Returns the changes of {@code amending} in {@code language}, from what {@code act} holds. It
   * gives the rule the place of each change of {@code amending} in {@code latest} ({@link
   * PlacesOfAText#place}), and the occurrence that holds the place ({@link PlacesOfAText#holder}).
   *
   * @param latest the tags of the latest text that is built ({@link
   *     TheHistoryOfAnAct#latestBuiltText}). Null if no text is built.
   */
  public List<Amendment> changesOf(
      Act act, ActIdentifier amending, Language language, @Nullable TextTags latest) {
    if (latest == null) {
      return new TheChangesOfAnAmendingAct(
              act.amendments(), amending, language, List.of(), Map.of(), Map.of())
          .answer();
    }
    var occurrences = TextOccurrences.of(latest.eIds());
    var placed = new HashMap<Amendment, Location.Found>();
    var holders = new HashMap<Amendment, Location.Found>();
    for (var amendment : act.amendments()) {
      if (amendment.act().equals(amending)) {
        places
            .place(amendment, occurrences, latest)
            .ifPresent(found -> placed.putIfAbsent(amendment, found));
        places
            .holder(amendment.location(), occurrences)
            .ifPresent(found -> holders.putIfAbsent(amendment, found));
      }
    }
    return new TheChangesOfAnAmendingAct(
            act.amendments(), amending, language, latest.eIds(), placed, holders)
        .answer();
  }

  /** Gathers which versions include {@code selected} and asks for its first and earlier texts. */
  public Optional<ActOverTime.AmendmentStart> firstTextOf(
      ActIdentifier selected, Inclusions included, List<Version> versions) {
    var including =
        versions.stream()
            .filter(version -> included.includes(version, selected))
            .collect(Collectors.toUnmodifiableSet());
    return new TheFirstTextOfAnAmendingAct(List.copyOf(versions), including).answer();
  }

  /**
   * Returns the last amending act of {@code act} that a version in {@code language} includes, or
   * the act itself if none.
   *
   * @param texts the tags of the texts in {@code language} that are built, by version
   */
  public ActIdentifier lastAmendingAct(Act act, Language language, Map<Version, TextTags> texts) {
    var included =
        versions
            .in(act, language)
            .map(timeline ->
                versions.inclusions(timeline, texts).through(timeline.versions().getLast()))
            .orElseGet(Set::of);
    return new TheLastAmendingActInAText(act.id(), amendingActsOf(act, language), included)
        .answer();
  }

  /**
   * Returns the text after {@code selected}, the act itself as adopted or an amending act, among
   * the versions of {@code included}, and the text before it. Empty if there is no such text.
   */
  public Optional<ActOverTime.AmendmentStart> textAfter(
      Act act, ActIdentifier selected, Inclusions included) {
    var all = included.timeline().versions();
    return selected.equals(act.id())
        ? new TheTextOfTheActAsAdopted(all).answer()
        : firstTextOf(selected, included, all);
  }

  /**
   * Returns the two versions of a comparison of {@code act} in {@code language}: the versions that
   * start on {@code from} and on {@code to}, what they include, and, if {@code only} is given, that
   * act and its first text. Empty if the act has no version in the language, if the two days are
   * not the first days of two versions in order, if {@code only} is not an act between the two
   * versions, or if that act has no first text.
   *
   * @param texts the tags of the texts in {@code language} that are built, by version
   */
  public Optional<VersionsCompared> versionsCompared(
      Act act,
      Language language,
      LocalDate from,
      LocalDate to,
      @Nullable String only,
      Map<Version, TextTags> texts) {
    return versions
        .in(act, language)
        .flatMap(timeline ->
            versions
                .versionsStartingOn(timeline, from, to)
                .flatMap(two -> {
                  var included = versions.inclusions(timeline, texts);
                  if (only == null) {
                    return Optional.of(
                        new VersionsCompared(timeline, two.from(), two.to(), included, null, null));
                  }
                  return versions
                      .oneBetween(included, two.from(), two.to(), only)
                      .flatMap(one ->
                          firstTextOf(one, included, timeline.versions())
                              .map(start ->
                                  new VersionsCompared(
                                      timeline, two.from(), two.to(), included, one, start)));
                }));
  }

  /**
   * Returns the days on which an amending act changes the act, each with its amending acts.
   *
   * @param amending the amending acts of the act, oldest first, with when each applies
   */
  public SortedMap<LocalDate, List<ActIdentifier>> daysOfChange(
      List<ActOverTime.Amending> amending) {
    var days = new TreeMap<LocalDate, List<ActIdentifier>>();
    amending.forEach(each -> addDaysOfChange(days, each.act(), each.applying()));
    return days;
  }

  /** Returns the days of change of {@code amending}, acts that amend {@code act}. */
  private SortedMap<LocalDate, List<ActIdentifier>> daysOfChange(
      Act act, List<ActIdentifier> amending) {
    var days = new TreeMap<LocalDate, List<ActIdentifier>>();
    amending.forEach(each ->
        addDaysOfChange(days, each, dates.applying(dates.of(act, each), Set.of()).orElse(null)));
    return days;
  }

  private void addDaysOfChange(
      SortedMap<LocalDate, List<ActIdentifier>> days,
      ActIdentifier amending,
      @Nullable Applying applying) {
    new TheDaysOfChange(applying)
        .answer()
        .forEach(day -> days.computeIfAbsent(day, _ -> new ArrayList<>()).add(amending));
  }

  /**
   * Returns Cellar's amendments of the provisions of {@code act} that count for two texts, placed
   * at the occurrences of the texts. The rule {@link CellarsAmendmentsThatCount} tells which
   * amendments count, and at which occurrences each is. The place of each amendment in each text is
   * its place by the rules of places ({@link PlacesOfAText#place}). Where that place is a deleted
   * provision that a text keeps, and not the live provision with the same eId, the amendment is not
   * at that eId.
   *
   * @param earlier the tags of the earlier text, with the eIds of its occurrences and of its kept
   *     deletions
   */
  public Amended amended(
      Act act, Version from, Version to, TextTags earlier, TextTags later, Language language) {
    var between = madeBetween(act, from, to, earlier, later, language);
    var before = TextOccurrences.of(earlier.eIds());
    var after = TextOccurrences.of(later.eIds());
    var eIdsOfTheLaterText = Set.copyOf(later.eIds());
    var byOccurrence = new LinkedHashMap<String, List<Amendment>>();
    var replacedAtTwoPlaces = new HashMap<String, String>();
    var unplaced = 0;
    for (var amendment : act.amendments()) {
      var counts =
          new CellarsAmendmentsThatCount(
                  amendment,
                  between.contains(amendment.act()),
                  language,
                  to.date(),
                  places.place(amendment, before, earlier).map(TheHistory::live).orElse(null),
                  places.place(amendment, after, later).map(TheHistory::live).orElse(null),
                  eIdsOfTheLaterText)
              .answer();
      if (counts.isEmpty()) {
        continue;
      }
      if (counts.orElseThrow().isEmpty()) {
        unplaced++;
      }
      for (var eId : counts.orElseThrow()) {
        byOccurrence.computeIfAbsent(eId, occurrence -> new ArrayList<>()).add(amendment);
      }
      if (amendment.role() == Role.REPLACEMENT) {
        var was =
            counts.orElseThrow().stream().filter(eId -> !eIdsOfTheLaterText.contains(eId)).toList();
        var is = counts.orElseThrow().stream().filter(eIdsOfTheLaterText::contains).toList();
        if (was.size() == 1 && is.size() == 1) {
          replacedAtTwoPlaces.put(was.getFirst(), is.getFirst());
        }
      }
    }
    return new Amended(byOccurrence, unplaced, replacedAtTwoPlaces);
  }

  /**
   * Returns the occurrences of {@code change} ({@link TheOccurrencesOfAChange}), from its place in
   * the first text of its amending act and in the text before it ({@link PlacesOfAText#place}).
   */
  public List<String> occurrencesOf(Amendment change, TextTags first, TextTags before) {
    return new TheOccurrencesOfAChange(place(change, first), place(change, before)).answer();
  }

  /**
   * Returns the other acts of the version of {@code amending} ({@link TheOtherActsOfItsVersion}).
   *
   * @param first the acts that the first text of {@code amending} includes
   */
  public List<ActIdentifier> otherActsOf(ActIdentifier amending, List<ActIdentifier> first) {
    return new TheOtherActsOfItsVersion(amending, first).answer();
  }

  /**
   * Returns the acts whose amendments can count for the texts of {@code from} and {@code to}
   * ({@link CellarsAmendmentsThatCount}): the acts between the two versions ({@link
   * TheVersions#between}), corrigenda included, and the amending acts between the two days ({@link
   * TheAmendingActsBetweenTwoDays}). The two texts are the texts that are built.
   */
  public Set<ActIdentifier> madeBetween(
      Act act, Version from, Version to, TextTags earlier, TextTags later, Language language) {
    var texts = new HashMap<Version, TextTags>();
    texts.put(from, earlier);
    texts.put(to, later);
    var included = versions.inclusions(versions.in(act, language).orElseThrow(), texts);
    var amending = amendingActsOf(act, language);
    var between = new HashSet<>(versions.between(included, from, to));
    amendingActsBetween(included, from, to, daysOfChange(act, amending), amending, null)
        .ifPresent(between::addAll);
    return between;
  }

  /**
   * Returns the amending acts between the versions {@code earlier} and {@code later} ({@link
   * TheAmendingActsBetweenTwoDays}).
   *
   * @param earlier the version of the earlier day, or null if the act has no text on that day
   * @param later the version of the later day, or null if the act has no text on that day
   * @param provision the history of the one provision, or null for the whole act
   */
  private Optional<List<ActIdentifier>> amendingActsBetween(
      Inclusions included,
      @Nullable Version earlier,
      @Nullable Version later,
      SortedMap<LocalDate, List<ActIdentifier>> daysOfChange,
      List<ActIdentifier> amendingActs,
      @Nullable ProvisionHistory provision) {
    return new TheAmendingActsBetweenTwoDays(
            included, earlier, later, daysOfChange, amendingActs, provision)
        .answer();
  }

  /**
   * Returns the amending acts between {@code first} and {@code day} ({@link
   * TheAmendingActsBetweenTwoDays}), from the versions of the two days. Empty if a day has no
   * version.
   *
   * @param provision the history of the one provision, or null for the whole act
   */
  public Optional<List<ActIdentifier>> amendingActsBetween(
      LawOverTime lawOverTime,
      ActOverTime overTime,
      LocalDate first,
      LocalDate day,
      @Nullable ProvisionHistory provision) {
    return versions
        .in(overTime.act(), overTime.language())
        .flatMap(timeline ->
            amendingActsBetween(
                versions.inclusions(timeline, lawOverTime.texts()),
                law.on(lawOverTime, first).shown(),
                law.on(lawOverTime, day).shown(),
                overTime.daysOfChange(),
                overTime.amendingActs().stream().map(ActOverTime.Amending::act).toList(),
                provision));
  }

  /**
   * Returns {@code history} as the history of two days: {@code first} and the day of the history.
   * It has the amending acts between the two days, in the order that the rule gives them.
   */
  public History between(History history, LocalDate first, LawOverTime lawOverTime) {
    var amendingActs = history.amendingActs();
    var found = amendingActsBetween(lawOverTime, history.overTime(), first, history.day(), null);
    var byAct = new HashMap<ActIdentifier, History.AmendingAct>();
    amendingActs.forEach(each -> byAct.putIfAbsent(each.act(), each));
    return new History(
        history.act(),
        history.reference(),
        history.language(),
        history.day(),
        first,
        history.today(),
        null,
        List.of(),
        history.dates(),
        history.unknownDays(),
        amendingActs,
        new History.Between(
            found.isPresent(),
            found.orElseGet(List::of).stream().map(byAct::get).filter(Objects::nonNull).toList()),
        history.corrigenda(),
        history.overTime());
  }

  /**
   * Returns what the comparison of the texts of {@code from} and {@code to} covers.
   *
   * @param occurrence the eId of the provision that the comparison is limited to, or null
   * @param texts the tags of the built texts in the language, by version
   */
  public ComparedDays comparedDays(
      ActOverTime overTime,
      Version from,
      Version to,
      @Nullable String occurrence,
      LocalDate toDay,
      Map<Version, TextTags> texts) {
    var text = occurrence == null ? null : texts.get(to);
    var provision =
        text == null || occurrence == null
            ? null
            : provisionOn(overTime, to, new ProvisionId.Occurrence(occurrence), texts, toDay);
    return new ComparedDays(
        overTime,
        amendingActsBetween(
                versions.inclusions(overTime.act(), overTime.language(), texts),
                from,
                to,
                overTime.daysOfChange(),
                overTime.amendingActs().stream().map(ActOverTime.Amending::act).toList(),
                provision == null ? null : provision.history())
            .orElseGet(List::of),
        provision);
  }

  /**
   * Returns the history of {@code provision} in the text of {@code reading}, on {@code day}.
   *
   * @param texts the tags of the built texts, including those of {@code reading}
   */
  public ProvisionOnADay provisionOn(
      ActOverTime overTime,
      Version reading,
      ProvisionId provision,
      Map<Version, TextTags> texts,
      LocalDate day) {
    var act = overTime.act();
    var language = overTime.language();
    var text = Objects.requireNonNull(texts.get(reading));
    var inclusions = versions.inclusions(act, language, texts);
    var history = history(act, language, provision, text, inclusions.through(reading));
    var changes =
        history.changes().stream()
            .map(change ->
                new ProvisionOnADay.Change(
                    change,
                    onTheDay(
                        act,
                        change.act(),
                        new TheDaysOfAChangeOfAProvision(change, null).answer(),
                        day)))
            .toList();
    var tagging =
        history.tagging().stream()
            .map(each ->
                new ProvisionOnADay.Tagging(
                    each,
                    onTheDay(
                        act, each, new TheDaysOfAChangeOfAProvision(null, null).answer(), day)))
            .toList();
    var deletions =
        history.deletions().stream()
            .map(each ->
                new ProvisionOnADay.Deletion(
                    each.act(),
                    onTheDay(
                        act,
                        each.act(),
                        new TheDaysOfAChangeOfAProvision(null, each).answer(),
                        day)))
            .toList();
    return new ProvisionOnADay(
        overTime,
        reading,
        provision,
        day,
        history,
        name(history, provision, text),
        changes,
        tagging,
        deletions,
        history.acts().stream()
            .filter(each -> !each.corrigendum())
            .flatMap(each ->
                inclusions.timeline().versions().stream()
                    .filter(version -> inclusions.includes(version, each))
                    .limit(1))
            .sorted(Comparator.comparing(Version::date))
            .toList());
  }

  /** Returns how a change of {@code amending} stands on {@code day}. */
  private ProvisionOnADay.OnTheDay onTheDay(
      Act act, ActIdentifier amending, Set<LocalDate> days, LocalDate day) {
    var dated = dates.of(act, amending);
    return new ProvisionOnADay.OnTheDay(
        dates.changeAppliesFrom(act.dates(), amending, days).orElse(null),
        dates.state(dated, days).on(day),
        dates.applying(dated, Set.of()).orElse(null));
  }

  /**
   * Returns the provisions of the text of {@code reading} that have a link to their history ({@link
   * TheHistoryOfAProvision.TheLinkToAHistory}): live occurrences, deleted provisions that the text
   * keeps, and the title. Empty if the text of {@code reading} is not built.
   */
  public List<ProvisionId> withALink(
      Act act, Language language, Version reading, Map<Version, TextTags> texts) {
    var text = texts.get(reading);
    if (text == null) {
      return List.of();
    }
    var included = versions.inclusions(act, language, texts).through(reading);
    var placed = places.places(act, text);
    var live = text.eIds().stream().distinct().filter(text::live).toList();
    var histories = new HashMap<String, ProvisionHistory>();
    live.forEach(eId ->
        histories.put(
            eId,
            history(act, language, new ProvisionId.Occurrence(eId), text, () -> placed, included)));
    var provisions = new ArrayList<ProvisionId>();
    live.forEach(eId -> provisions.add(new ProvisionId.Occurrence(eId)));
    text.deletedOccurrences().values().stream()
        .flatMap(Set::stream)
        .distinct()
        .sorted()
        .forEach(eId -> provisions.add(new ProvisionId.Deleted(eId)));
    provisions.add(new ProvisionId.Title());
    return provisions.stream()
        .filter(provision -> {
          var history =
              provision instanceof ProvisionId.Occurrence(var eId) && histories.containsKey(eId)
                  ? histories.get(eId)
                  : history(act, language, provision, text, () -> placed, included);
          var holder = holder(provision, live).map(histories::get).orElse(null);
          return link(Objects.requireNonNull(history), holder) == HistoryLink.SHOWN;
        })
        .toList();
  }

  /**
   * Returns what a page gives for the history of {@code provision} in the text of {@code reading}
   * ({@link TheHistoryOfAProvision.TheLinkToAHistory}).
   *
   * @param texts the tags of the built texts, including those of {@code reading}
   */
  public HistoryLink link(
      Act act,
      Language language,
      Version reading,
      ProvisionId provision,
      Map<Version, TextTags> texts) {
    var text = Objects.requireNonNull(texts.get(reading));
    if (!text.has(provision)) {
      return HistoryLink.NONE;
    }
    var included = versions.inclusions(act, language, texts).through(reading);
    var placed = places.places(act, text);
    var live = text.eIds().stream().distinct().filter(text::live).toList();
    return link(
        history(act, language, provision, text, () -> placed, included),
        holder(provision, live)
            .map(eId ->
                history(
                    act, language, new ProvisionId.Occurrence(eId), text, () -> placed, included))
            .orElse(null));
  }

  /**
   * Gives the rule the acts of {@code history}, the acts that Cellar names a change of at the
   * provision itself, and the acts of the history of the provision that holds it.
   */
  private static HistoryLink link(ProvisionHistory history, @Nullable ProvisionHistory holder) {
    var itself =
        history.changes().stream()
            .map(Amendment::act)
            .filter(each -> !history.holders().containsKey(each))
            .distinct()
            .toList();
    return new TheHistoryOfAProvision.TheLinkToAHistory(
            history.acts(), itself, holder == null ? List.of() : holder.acts())
        .answer();
  }

  /**
   * Returns the nearest live occurrence of {@code live} that holds {@code provision} ({@link
   * Amended#in}). The title has none.
   */
  private static Optional<String> holder(ProvisionId provision, List<String> live) {
    return switch (provision) {
      case ProvisionId.Occurrence(var eId) -> holder(eId, live);
      case ProvisionId.Deleted(var eId) -> holder(eId, live);
      case ProvisionId.Title _ -> Optional.empty();
    };
  }

  private static Optional<String> holder(String eId, List<String> live) {
    return live.stream()
        .filter(each -> !each.equals(eId) && Amended.in(eId, each))
        .max(Comparator.comparingInt(String::length));
  }

  /**
   * Returns the acts that changed {@code provision} in the text of {@code reading} ({@link
   * TheHistoryOfAnAct}).
   *
   * @param texts the tags of the built texts, including those of {@code reading}
   */
  public ProvisionHistory history(
      Act act,
      Language language,
      Version reading,
      ProvisionId provision,
      Map<Version, TextTags> texts) {
    return history(
        act,
        language,
        provision,
        Objects.requireNonNull(texts.get(reading)),
        versions.inclusions(act, language, texts).through(reading));
  }

  private ProvisionHistory history(
      Act act,
      Language language,
      ProvisionId provision,
      TextTags text,
      Set<ActIdentifier> included) {
    return history(act, language, provision, text, () -> places.places(act, text), included);
  }

  private ProvisionHistory history(
      Act act,
      Language language,
      ProvisionId provision,
      TextTags text,
      Supplier<List<PlacedChange>> placed,
      Set<ActIdentifier> included) {
    return new TheHistoryOfAnAct(
            act.id(), language, provision, text, act.amendments(), placed, included, order(act))
        .answer();
  }

  /**
   * Returns the name of {@code provision}, as a change at it names it. Each change in the history
   * of the title is at the title, so the first change names it.
   */
  private @Nullable String name(ProvisionHistory history, ProvisionId provision, TextTags text) {
    return history.changes().stream()
        .filter(change ->
            switch (provision) {
              case ProvisionId.Occurrence(var eId) -> isAt(change, eId, text);
              case ProvisionId.Deleted(var eId) -> isAt(change, eId, text);
              case ProvisionId.Title _ -> true;
            })
        .map(change -> change.place().words())
        .filter(not(String::isEmpty))
        .findFirst()
        .orElse(null);
  }

  /** Returns whether Cellar annotates {@code change} at the occurrence {@code eId} itself. */
  private boolean isAt(Amendment change, String eId, TextTags text) {
    return places
        .in(change.location(), TextOccurrences.of(text.eIds()))
        .filter(found -> !found.within() && found.eIds().equals(List.of(eId)))
        .isPresent();
  }

  /**
   * Returns {@code amending} in the history of {@code act} on {@code day}.
   *
   * @param built the tags of the texts of the act in {@code language} that are built
   */
  public AmendingHistory amendingHistory(
      Act act,
      ActIdentifier amending,
      Language language,
      LocalDate day,
      LocalDate today,
      Map<Version, TextTags> built) {
    var latest =
        TheHistoryOfAnAct.latestBuiltText(versions.versions(act, language), built).orElse(null);
    var included = versions.in(act, language).map(timeline -> versions.inclusions(timeline, built));
    var shown = included.flatMap(each -> firstTextOf(amending, each, each.timeline().versions()));
    var texts = shown.flatMap(pair -> twoTexts(pair, built)).orElse(null);
    var dated = dates.of(act, amending);
    var changes =
        changesOf(act, amending, language, latest).stream()
            .map(change -> change(act, dated, change, day, texts))
            .toList();
    return new AmendingHistory(
        amending,
        day,
        today,
        latest,
        texts,
        amending(act, amending, language).stands().on(day),
        dates.applying(dated, Set.of()).orElse(null),
        changes,
        parts(dated, changes, day),
        otherActsOf(
            amending,
            shown.flatMap(pair -> included.map(each -> each.of(pair.first()))).orElseGet(List::of)),
        corrigendaOf(act, amending, language).stream()
            .map(each ->
                new History.Corrigendum(
                    each,
                    citations.reference(act, each, language),
                    changesOf(act, each, language, null)))
            .toList(),
        of(act, language));
  }

  private AmendingHistory.Change change(
      Act act,
      DatedAct dated,
      Amendment change,
      LocalDate day,
      AmendingHistory.@Nullable TwoTexts texts) {
    var days = ActDates.days(change);
    return new AmendingHistory.Change(
        change,
        dates.changeAppliesFrom(act.dates(), dated.id(), days).orElse(null),
        dates.state(dated, days).on(day),
        texts == null ? List.of() : occurrencesOf(change, texts.after(), texts.before()));
  }

  /** Returns the place of {@code change} in {@code text} ({@link PlacesOfAText#place}), or null. */
  private Location.@Nullable Found place(Amendment change, TextTags text) {
    return places.place(change, TextOccurrences.of(text.eIds()), text).orElse(null);
  }

  private List<AmendingHistory.Part> parts(
      DatedAct dated, List<AmendingHistory.Change> changes, LocalDate day) {
    return new ThePartsOfAnAmendingAct(
            changes.stream().map(change -> Optional.ofNullable(change.appliesFrom())).toList())
        .answer().stream()
            .map(each -> {
              var from = each.from();
              return new AmendingHistory.Part(
                  from,
                  each.changes(),
                  from == null ? null : dates.state(dated, Set.of(from)).on(day));
            })
            .toList();
  }

  private static Optional<AmendingHistory.TwoTexts> twoTexts(
      ActOverTime.AmendmentStart pair, Map<Version, TextTags> built) {
    var earlier = pair.earlier();
    return earlier == null
        ? Optional.empty()
        : Optional.ofNullable(built.get(earlier))
            .flatMap(before ->
                Optional.ofNullable(built.get(pair.first()))
                    .map(after ->
                        new AmendingHistory.TwoTexts(earlier, pair.first(), before, after)));
  }

  /**
   * Returns {@code found} without the deleted provisions that it is at, where a text also has a
   * live provision with the same eId ({@link Location.Found#live}).
   */
  private static Location.Found live(Location.Found found) {
    return new Location.Found(found.live(), found.within());
  }
}
