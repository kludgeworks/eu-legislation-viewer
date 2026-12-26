// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location.Found;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Supplier;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The feature "The history of an act". The answer is the history of one provision of a text: the
 * answer of the first rule of {@link TheHistoryOfAProvision} that applies, in the order title,
 * deleted provision, provision. This file also has the rules of the feature that are alone at their
 * question, in the order of the feature. A rule reads facts and gives one new fact: the act as
 * Cellar has it, the texts that are built, or a fact that an earlier rule gave. {@link TheHistory}
 * asks the rules in order.
 *
 * @param act the act itself. It is not in its own history.
 * @param language the language of the text
 * @param provision the provision of the text
 * @param text the tags of the text
 * @param amendments Cellar's amendments of the act. Only the rule of the title reads them.
 * @param places the place of each change in the text ({@link PlacesOfAText#places})
 * @param included the acts that the text includes
 * @param order the order of the amending acts, the oldest first
 */
public record TheHistoryOfAnAct(
    ActIdentifier act,
    Language language,
    ProvisionId provision,
    TextTags text,
    List<Amendment> amendments,
    Supplier<List<PlacedChange>> places,
    Set<ActIdentifier> included,
    Comparator<ActIdentifier> order)
    implements Rule<ProvisionHistory> {

  public TheHistoryOfAnAct {
    amendments = List.copyOf(amendments);
    included = Set.copyOf(included);
  }

  @Override
  public ProvisionHistory answer() {
    return new TheHistoryOfAProvision.TheHistoryOfTheTitle(
            act, language, provision, text, amendments, included, order)
        .answer()
        .or(() ->
            new TheHistoryOfAProvision.TheHistoryOfADeletedProvision(
                    act, language, provision, text, places, included, order)
                .answer())
        .orElseGet(() ->
            new TheHistoryOfAProvision.TheHistoryOfAProvisionRule(
                    act, language, provision, text, places, included, order)
                .answer());
  }

  /**
   * The amending acts of an act: the acts that its versions in the language integrate, and the acts
   * whose amendments Cellar annotates. If no version is in the language, all its versions count.
   * For example, no version of 692/2008 is in Irish, and its versions integrate 519/2013, which
   * Cellar annotates no amendment of. The act itself, the corrigenda, and an act that corrects only
   * other languages are left out. The answer is in no order.
   *
   * @param act the act itself
   * @param inTheLanguage the versions of the act in the language ({@link TheVersions#versions}).
   *     Empty if no version is in the language.
   * @param versions all the versions of the act
   * @param amendments Cellar's amendments of the act, with the languages of each
   * @param language the language of the text
   */
  record TheAmendingActsOfAnAct(
      ActIdentifier act,
      List<Version> inTheLanguage,
      List<Version> versions,
      List<Amendment> amendments,
      Language language)
      implements Rule<List<ActIdentifier>> {

    TheAmendingActsOfAnAct {
      inTheLanguage = List.copyOf(inTheLanguage);
      versions = List.copyOf(versions);
      amendments = List.copyOf(amendments);
    }

    @Override
    public List<ActIdentifier> answer() {
      var named = new LinkedHashSet<ActIdentifier>();
      (inTheLanguage.isEmpty() ? versions : inTheLanguage)
          .forEach(each -> named.addAll(each.integrates()));
      amendments.forEach(each -> named.add(each.act()));
      return named.stream()
          .filter(each ->
              !each.equals(act)
                  && !each.corrigendum()
                  && TheHistoryOfAProvision.inLanguage(amendments, each, language))
          .toList();
    }
  }

  /**
   * The amending acts are in the sequence of their publication in the Official Journal, as the
   * consolidated text lists them. The oldest is first. Two acts of one day are in the sequence of
   * their CELEX numbers. An act for which Cellar gives no day of publication is last. The facts are
   * how each act was published; the answer is the order of the amending acts.
   *
   * @param publications how each act that Cellar names for the act was published ({@link
   *     Act#publications})
   */
  record TheOrderOfTheAmendingActs(Map<ActIdentifier, Publication> publications)
      implements Rule<Comparator<ActIdentifier>> {

    TheOrderOfTheAmendingActs {
      publications = Map.copyOf(publications);
    }

    @Override
    public Comparator<ActIdentifier> answer() {
      return Comparator.comparing(
              (ActIdentifier each) -> published(publications, each).orElse(null),
              Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparing(ActIdentifier::celex);
    }

    /** Returns the day on which the Official Journal published {@code amending}. */
    static Optional<LocalDate> published(
        Map<ActIdentifier, Publication> publications, ActIdentifier amending) {
      return Optional.ofNullable(publications.get(amending))
          .map(Publication::journal)
          .map(Publication.Journal::published);
    }
  }

  /** Returns the day on which the Official Journal published {@code amending}. */
  public static Optional<LocalDate> published(Act act, ActIdentifier amending) {
    return TheOrderOfTheAmendingActs.published(act.publications(), amending);
  }

  /**
   * The changes of an amending act are Cellar's amendments of it that change the text in the
   * language. They are in the order of the latest text that is built: a change has the position of
   * its place in that text. A place that the text does not have has the position of the occurrence
   * that holds it. A change with neither is after the others. While no text is built, the changes
   * are in the order of the data.
   *
   * @param amendments Cellar's amendments of the act, in the order of the data
   * @param amending the amending act
   * @param language the language of the text
   * @param latest the eIds of the latest text that is built, in their order. Empty if no text is
   *     built.
   * @param places the place in that text of each change that it has ({@link PlacesOfAText#place})
   * @param holders the occurrence of that text that holds the place of each change, where the text
   *     does not have the place ({@link PlacesOfAText#holder})
   */
  record TheChangesOfAnAmendingAct(
      List<Amendment> amendments,
      ActIdentifier amending,
      Language language,
      List<String> latest,
      Map<Amendment, Found> places,
      Map<Amendment, Found> holders)
      implements Rule<List<Amendment>> {

    TheChangesOfAnAmendingAct {
      amendments = List.copyOf(amendments);
      latest = List.copyOf(latest);
      places = Map.copyOf(places);
      holders = Map.copyOf(holders);
    }

    @Override
    public List<Amendment> answer() {
      return amendments.stream()
          .filter(each -> each.act().equals(amending) && each.changes(language))
          .sorted(
              Comparator.comparing(change ->
                  Optional.ofNullable(places.get(change))
                      .or(() -> Optional.ofNullable(holders.get(change)))
                      .map(found -> latest.indexOf(found.eIds().getFirst()))
                      .orElse(Integer.MAX_VALUE)))
          .toList();
    }
  }

  /**
   * Returns the tags of the latest text that is built, or empty if none is.
   *
   * @param versions the versions of the act in one language, the oldest first
   */
  public static Optional<TextTags> latestBuiltText(
      List<Version> versions, Map<Version, TextTags> built) {
    return versions.reversed().stream().map(built::get).filter(Objects::nonNull).findFirst();
  }

  /**
   * The corrigenda of an act that change its text in the language, in the order of their numbers. A
   * corrigendum is published only in the languages that it corrects. A corrigendum counts only if
   * the versions in the language integrate it, or if Cellar annotates amendments of it. If no
   * version is in the language, all its versions count.
   *
   * @param corrected the act that the corrigenda correct: the act itself or an amending act
   * @param inTheLanguage the versions of the act in the language. Empty if no version is in the
   *     language.
   * @param versions all the versions of the act
   * @param amendments Cellar's amendments of the act, with the languages of each
   * @param publications how each act that Cellar names was published, with its titles
   * @param language the language of the text
   */
  record TheCorrigendaOfAnAct(
      ActIdentifier corrected,
      List<Version> inTheLanguage,
      List<Version> versions,
      List<Amendment> amendments,
      Map<ActIdentifier, Publication> publications,
      Language language)
      implements Rule<List<ActIdentifier>> {

    TheCorrigendaOfAnAct {
      inTheLanguage = List.copyOf(inTheLanguage);
      versions = List.copyOf(versions);
      amendments = List.copyOf(amendments);
      publications = Map.copyOf(publications);
    }

    @Override
    public List<ActIdentifier> answer() {
      var named = new LinkedHashSet<ActIdentifier>();
      (inTheLanguage.isEmpty() ? versions : inTheLanguage)
          .forEach(each -> named.addAll(each.integrates()));
      amendments.forEach(each -> named.add(each.act()));
      return named.stream()
          .filter(each -> each.corrected().equals(Optional.of(corrected)))
          .filter(each -> TheHistoryOfAProvision.inLanguage(amendments, each, language))
          .filter(each ->
              Optional.ofNullable(publications.get(each))
                  .map(publication -> publication.title(language).isPresent())
                  .orElse(true))
          .sorted(Comparator.comparing(ActIdentifier::celex))
          .toList();
    }
  }

  /**
   * The first text of an amending act is the first text that includes it, and its earlier text is
   * the text before it. Empty if no text includes the act.
   *
   * @param versions the versions of the act in the language, in date order
   * @param including the versions that include the amending act
   */
  record TheFirstTextOfAnAmendingAct(List<Version> versions, Set<Version> including)
      implements Rule<Optional<ActOverTime.AmendmentStart>> {

    TheFirstTextOfAnAmendingAct {
      versions = List.copyOf(versions);
      including = Set.copyOf(including);
    }

    @Override
    public Optional<ActOverTime.AmendmentStart> answer() {
      for (int i = 0; i < versions.size(); i++) {
        var version = versions.get(i);
        if (including.contains(version)) {
          return Optional.of(
              new ActOverTime.AmendmentStart(i == 0 ? null : versions.get(i - 1), version));
        }
      }
      return Optional.empty();
    }
  }

  /**
   * The occurrences of a change are those of the first text of its amending act: the place itself,
   * or else the occurrences that the place is in. Only if that text does not have the place are
   * they those of the text before it.
   *
   * @param inTheFirstText the place of the change in the first text of its amending act ({@link
   *     PlacesOfAText#place}). Null if that text does not have it.
   * @param inTheTextBefore the same for the text before the first text
   */
  record TheOccurrencesOfAChange(@Nullable Found inTheFirstText, @Nullable Found inTheTextBefore)
      implements Rule<List<String>> {

    @Override
    public List<String> answer() {
      var found = inTheFirstText != null ? inTheFirstText : inTheTextBefore;
      return found == null ? List.of() : found.eIds();
    }
  }

  /**
   * For a change with no tag, the data does not say which act of the version made it: the amending
   * act, or one of the other acts that its first version integrates. Corrigenda do not count.
   *
   * @param amending the amending act
   * @param first the acts that the first text of the amending act includes
   */
  record TheOtherActsOfItsVersion(ActIdentifier amending, List<ActIdentifier> first)
      implements Rule<List<ActIdentifier>> {

    TheOtherActsOfItsVersion {
      first = List.copyOf(first);
    }

    @Override
    public List<ActIdentifier> answer() {
      return first.stream().filter(each -> !each.corrigendum() && !each.equals(amending)).toList();
    }
  }

  /**
   * The amending acts between two days are the acts that some versions include ({@link
   * TheVersions#inclusions}). These versions start after the version of the earlier day, and the
   * last of them is the version of the later day. An act that an earlier version includes is also
   * between the two days if a later part of it starts to apply on the first day of one of these
   * versions ({@link TheDaysOfChange}). The acts are in the order of the versions. Only amending
   * acts count: a corrigendum is not one. For one provision, they are those of them that are in the
   * history of the provision. The answer is empty if one of the days is before the first version of
   * the act.
   *
   * <p>For example, the text of 767/2008 of 29 December 2017 tags 2017/2226, and Cellar lists it
   * only from the version of 11 June 2019. 2024/1619 is between the texts of 2013/36 of 17 January
   * 2025 and of 11 January 2026: a part of it applies from 11 January 2026.
   *
   * @param included the acts that each version includes
   * @param earlier the version of the earlier day. Null if the act has no text on that day.
   * @param later the version of the later day. Null if the act has no text on that day.
   * @param daysOfChange the days on which an amending act changes the act, each with its acts
   * @param amendingActs the amending acts of the act
   * @param provision the history of the one provision, or null for the whole act
   */
  record TheAmendingActsBetweenTwoDays(
      Inclusions included,
      @Nullable Version earlier,
      @Nullable Version later,
      SortedMap<LocalDate, List<ActIdentifier>> daysOfChange,
      List<ActIdentifier> amendingActs,
      @Nullable ProvisionHistory provision)
      implements Rule<Optional<List<ActIdentifier>>> {

    TheAmendingActsBetweenTwoDays {
      var copy = new TreeMap<>(daysOfChange);
      copy.replaceAll((day, acts) -> List.copyOf(acts));
      daysOfChange = Collections.unmodifiableSortedMap(copy);
      amendingActs = List.copyOf(amendingActs);
    }

    @Override
    public Optional<List<ActIdentifier>> answer() {
      if (earlier == null || later == null) {
        return Optional.empty();
      }
      var before = new HashSet<ActIdentifier>();
      var between = new LinkedHashSet<ActIdentifier>();
      for (var version : included.timeline().versions()) {
        var acts = included.of(version);
        if (version.date().isAfter(earlier.date()) && !version.date().isAfter(later.date())) {
          between.addAll(acts);
          daysOfChange.getOrDefault(version.date(), List.of()).stream()
              .filter(before::contains)
              .forEach(between::add);
        }
        before.addAll(acts);
      }
      var changed = provision == null ? null : Set.copyOf(provision.acts());
      return Optional.of(
          between.stream()
              .filter(amendingActs::contains)
              .filter(each -> changed == null || changed.contains(each))
              .toList());
    }
  }

  /**
   * The parts of an amending act are its changes, grouped by the day from which they apply, in the
   * order of the days. The changes for which the data gives no one day are one part, and it is
   * last. For example, 2021/255 on 2015/1998.
   *
   * @param days the day from which each change of the amending act applies. The day of a change is
   *     empty if the data gives no one day.
   */
  record ThePartsOfAnAmendingAct(List<Optional<LocalDate>> days)
      implements Rule<List<ThePartsOfAnAmendingAct.Part>> {

    ThePartsOfAnAmendingAct {
      days = List.copyOf(days);
    }

    /**
     * The changes that apply from one day.
     *
     * @param from the day. Null for the changes for which the data gives no one day.
     * @param changes how many changes apply from it
     */
    @ValueObject
    record Part(@Nullable LocalDate from, int changes) {}

    @Override
    public List<Part> answer() {
      var counts =
          new TreeMap<Optional<LocalDate>, Integer>(
              Comparator.comparing((Optional<LocalDate> each) -> each.orElse(LocalDate.MAX)));
      days.forEach(day -> counts.merge(day, 1, Integer::sum));
      return counts.entrySet().stream()
          .map(each -> new Part(each.getKey().orElse(null), each.getValue()))
          .toList();
    }
  }

  /**
   * Returns the changes that Cellar annotates at each occurrence of a text that change it in {@code
   * language}, by the eId of the occurrence. A change whose place is a deleted provision that the
   * text keeps is not at the live provision with the same eId ({@link Location.Found#live}).
   *
   * @param included the acts that the text includes
   * @param places the place of each change in the text ({@link PlacesOfAText#places})
   */
  public static Map<String, List<Amendment>> changedOccurrences(
      List<PlacedChange> places, Language language, Set<ActIdentifier> included) {
    var byOccurrence = new LinkedHashMap<String, List<Amendment>>();
    for (var each : places) {
      if (included.contains(each.change().act()) && each.change().changes(language)) {
        each.place()
            .live()
            .forEach(eId ->
                byOccurrence.computeIfAbsent(eId, _ -> new ArrayList<>()).add(each.change()));
      }
    }
    return byOccurrence;
  }
}
