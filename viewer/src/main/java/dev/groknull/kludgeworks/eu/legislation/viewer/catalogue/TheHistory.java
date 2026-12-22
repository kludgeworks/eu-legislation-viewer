// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistoryOfAnAct.TheAmendingActsOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistoryOfAnAct.TheChangesOfAnAmendingAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistoryOfAnAct.TheCorrigendaOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistoryOfAnAct.TheFirstTextOfAnAmendingAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistoryOfAnAct.TheOrderOfTheAmendingActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.plugin.core.PluginRegistry;

/**
 * Asks the rules of the history of an act ({@link TheHistoryOfAnAct}, {@link TheDaysOfChange} and
 * {@link CellarsAmendmentsThatCount}) in order. It finds the facts that the rules read and gives
 * each answer to the facts of the next rule. It decides nothing about the law.
 */
@Service
public class TheHistory {

  private final TheAmendingActsOfAnAct amendingActs;
  private final TheOrderOfTheAmendingActs order;
  private final TheChangesOfAnAmendingAct changes;
  private final TheCorrigendaOfAnAct corrigenda;
  private final TheFirstTextOfAnAmendingAct firstText;
  private final PluginRegistry<TheDaysOfChange, TheDaysOfChange.Facts> daysOfChange;
  private final PluginRegistry<CellarsAmendmentsThatCount, CellarsAmendmentsThatCount.Facts>
      counting;
  private final DatesOfAnAct dates;
  private final PlacesOfAText places;

  TheHistory(
      TheAmendingActsOfAnAct amendingActs,
      TheOrderOfTheAmendingActs order,
      TheChangesOfAnAmendingAct changes,
      TheCorrigendaOfAnAct corrigenda,
      TheFirstTextOfAnAmendingAct firstText,
      List<TheDaysOfChange> daysOfChange,
      List<CellarsAmendmentsThatCount> counting,
      DatesOfAnAct dates,
      PlacesOfAText places) {
    this.amendingActs = amendingActs;
    this.order = order;
    this.changes = changes;
    this.corrigenda = corrigenda;
    this.firstText = firstText;
    this.daysOfChange = PluginRegistry.of(daysOfChange);
    this.counting = PluginRegistry.of(counting);
    this.dates = dates;
    this.places = places;
  }

  /**
   * Works out what the rules tell of {@code act}, by its changes to the text in {@code language}.
   * It asks the rules in order, each one time for each act and each change:
   *
   * <ol>
   *   <li>What the dates of the act, and of each amending act, tell ({@link DatesOfAnAct}).
   *   <li>The states of the act itself.
   *   <li>The amending acts, in order, each with its changes.
   *   <li>The states of each change, and from them how its amending act stands.
   *   <li>The corrigenda.
   *   <li>The days of change.
   * </ol>
   */
  public ActOverTime of(Act act, Language language) {
    var state = dates.state(dates.of(act, act.id()), act);
    var amending =
        amendingActsOf(act, language).stream()
            .map(each -> dates.amending(act, each, language))
            .toList();
    var corrected =
        corrigendaOf(act, act.id(), language).stream()
            .map(each ->
                new History.Corrigendum(
                    each,
                    History.Reference.of(act, each, language),
                    changesOf(act, each, language, null)))
            .toList();
    return new ActOverTime(act, language, state, amending, corrected, daysOfChange(amending));
  }

  /** Returns the order of the amending acts of {@code act}: the oldest is first. */
  public Comparator<ActIdentifier> order(Act act) {
    return order.answer(act);
  }

  /** Returns the amending acts of {@code act}, in their order: the oldest is first. */
  public List<ActIdentifier> amendingActsOf(Act act, Language language) {
    return amendingActs
        .answer(
            new TheAmendingActsOfAnAct.Facts(
                act.id(),
                act.versions(language),
                act.timeline().versions(),
                act.amendments(),
                language))
        .stream()
        .sorted(order(act))
        .toList();
  }

  /**
   * Returns the corrigenda of {@code corrected} in {@code language}, from what {@code act} holds.
   */
  public List<ActIdentifier> corrigendaOf(Act act, ActIdentifier corrected, Language language) {
    var named = new LinkedHashSet<ActIdentifier>();
    var inTheLanguage = act.versions(language);
    var versions = inTheLanguage.isEmpty() ? act.timeline().versions() : inTheLanguage;
    versions.forEach(each -> named.addAll(each.integrates()));
    act.amendments().forEach(each -> named.add(each.act()));
    return corrigenda.answer(
        new TheCorrigendaOfAnAct.Facts(
            corrected, named, act.amendments(), act.publications(), language));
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
      return changes.answer(
          new TheChangesOfAnAmendingAct.Facts(
              act.amendments(), amending, language, List.of(), Map.of(), Map.of()));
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
    return changes.answer(
        new TheChangesOfAnAmendingAct.Facts(
            act.amendments(), amending, language, latest.eIds(), placed, holders));
  }

  /** Gathers which versions include {@code selected} and asks for its first and earlier texts. */
  public Optional<ActOverTime.AmendmentStart> firstTextOf(
      ActIdentifier selected, Inclusions included, List<Version> versions) {
    var including =
        versions.stream()
            .filter(version -> included.includes(version, selected))
            .collect(Collectors.toUnmodifiableSet());
    return firstText.answer(
        new TheFirstTextOfAnAmendingAct.Facts(List.copyOf(versions), including));
  }

  /**
   * Returns the days on which an amending act changes the act, each with its amending acts.
   *
   * @param amending the amending acts of the act, oldest first, with when each applies
   */
  public SortedMap<LocalDate, List<ActIdentifier>> daysOfChange(
      List<ActOverTime.Amending> amending) {
    var days = new TreeMap<LocalDate, List<ActIdentifier>>();
    for (var each : amending) {
      var facts = new TheDaysOfChange.Facts(each.applying());
      daysOfChange
          .getRequiredPluginFor(facts)
          .answer(facts)
          .forEach(day -> days.computeIfAbsent(day, _ -> new ArrayList<>()).add(each.act()));
    }
    return days;
  }

  /**
   * Returns Cellar's amendments of the provisions of {@code act} that count for two texts, placed
   * at the occurrences of the texts. The point {@link CellarsAmendmentsThatCount} tells which
   * amendments count, and at which occurrences each is. The place of each amendment in each text is
   * its place by the rules of places ({@link PlacesOfAText#place}). Where that place is a deleted
   * provision that a text keeps, and not the live provision with the same eId, the amendment is not
   * at that eId.
   *
   * @param from the version of the earlier text
   * @param to the version of the later text
   * @param earlier the tags of the earlier text, with the eIds of its occurrences and of its kept
   *     deletions
   * @param later the same for the later text
   * @param language the language of the two texts
   */
  public Amended amended(
      Act act, Version from, Version to, TextTags earlier, TextTags later, Language language) {
    var between = act.integratedBetween(from, to);
    var before = TextOccurrences.of(earlier.eIds());
    var after = TextOccurrences.of(later.eIds());
    var byOccurrence = new LinkedHashMap<String, List<Amendment>>();
    var unplaced = 0;
    for (var amendment : act.amendments()) {
      var facts =
          new CellarsAmendmentsThatCount.Facts(
              amendment,
              between.contains(amendment.act()),
              language,
              to.date(),
              places.place(amendment, before, earlier).map(TheHistory::live).orElse(null),
              places.place(amendment, after, later).map(TheHistory::live).orElse(null));
      var counts = counting.getRequiredPluginFor(facts).answer(facts);
      if (counts.isEmpty()) {
        continue;
      }
      if (counts.orElseThrow().isEmpty()) {
        unplaced++;
      }
      for (var eId : counts.orElseThrow()) {
        byOccurrence.computeIfAbsent(eId, occurrence -> new ArrayList<>()).add(amendment);
      }
    }
    return new Amended(byOccurrence, unplaced);
  }

  /**
   * Returns {@code found} without the deleted provisions that it is at, where a text also has a
   * live provision with the same eId ({@link Location.Found#live}).
   */
  private static Location.Found live(Location.Found found) {
    return new Location.Found(found.live(), found.within());
  }
}
