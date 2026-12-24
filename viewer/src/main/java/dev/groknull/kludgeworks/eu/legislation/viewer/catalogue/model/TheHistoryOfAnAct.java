// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location.Found;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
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
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The feature "The history of an act": its rules that are alone at their question, in the order of
 * the feature. The rules of the history of one provision are in {@link TheHistoryOfAProvision}. A
 * rule reads facts and gives one new fact: the act as Cellar has it, the texts that are built, or a
 * fact that an earlier rule gave. It does not call another rule: {@link TheHistory} asks the rules
 * in order.
 */
public final class TheHistoryOfAnAct {

  private TheHistoryOfAnAct() {}

  /**
   * The amending acts of an act: the acts that its versions in the language integrate, and the acts
   * whose amendments Cellar annotates. If no version is in the language, all its versions count.
   * For example, no version of 692/2008 is in Irish, and its versions integrate 519/2013, which
   * Cellar annotates no amendment of. The act itself, the corrigenda, and an act that corrects only
   * other languages are left out. The answer is in no order.
   */
  @Kludgement(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-amending-acts-of-an-act")
  static final class TheAmendingActsOfAnAct
      implements Rule<TheAmendingActsOfAnAct.Facts, List<ActIdentifier>> {

    /**
     * The facts that the rule reads.
     *
     * @param act the act itself
     * @param inTheLanguage the versions of the act in the language ({@link TheVersions#versions}).
     *     Empty if no version is in the language.
     * @param versions all the versions of the act
     * @param amendments Cellar's amendments of the act, with the languages of each
     * @param language the language of the text
     */
    @ValueObject
    record Facts(
        ActIdentifier act,
        List<Version> inTheLanguage,
        List<Version> versions,
        List<Amendment> amendments,
        Language language) {
      Facts {
        inTheLanguage = List.copyOf(inTheLanguage);
        versions = List.copyOf(versions);
        amendments = List.copyOf(amendments);
      }
    }

    @Override
    public List<ActIdentifier> answer(TheAmendingActsOfAnAct.Facts facts) {
      var named = new LinkedHashSet<ActIdentifier>();
      (facts.inTheLanguage().isEmpty() ? facts.versions() : facts.inTheLanguage())
          .forEach(each -> named.addAll(each.integrates()));
      facts.amendments().forEach(each -> named.add(each.act()));
      return named.stream()
          .filter(each ->
              !each.equals(facts.act())
                  && !each.corrigendum()
                  && inLanguage(facts.amendments(), each, facts.language()))
          .toList();
    }
  }

  /**
   * The amending acts are in the sequence of their publication in the Official Journal, as the
   * consolidated text lists them. The oldest is first. Two acts of one day are in the sequence of
   * their CELEX numbers. An act for which Cellar gives no day of publication is last. The facts are
   * the act; the answer is the order of its amending acts.
   */
  @Kludgement(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-order-of-the-amending-acts")
  static final class TheOrderOfTheAmendingActs implements Rule<Act, Comparator<ActIdentifier>> {

    @Override
    public Comparator<ActIdentifier> answer(Act act) {
      return Comparator.comparing(
              (ActIdentifier each) -> published(act, each).orElse(null),
              Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparing(ActIdentifier::celex);
    }
  }

  /** Returns the day on which the Official Journal published {@code amending}. */
  public static Optional<LocalDate> published(Act act, ActIdentifier amending) {
    return act.publication(amending).map(Publication::journal).map(Publication.Journal::published);
  }

  /**
   * The changes of an amending act are Cellar's amendments of it that change the text in the
   * language. They are in the order of the latest text that is built: a change has the position of
   * its place in that text. A place that the text does not have has the position of the occurrence
   * that holds it. A change with neither is after the others. While no text is built, the changes
   * are in the order of the data.
   */
  @Kludgement(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-changes-of-an-amending-act")
  static final class TheChangesOfAnAmendingAct
      implements Rule<TheChangesOfAnAmendingAct.Facts, List<Amendment>> {

    /**
     * The facts that the rule reads.
     *
     * @param amendments Cellar's amendments of the act, in the order of the data
     * @param amending the amending act
     * @param language the language of the text
     * @param latest the eIds of the latest text that is built, in their order. Empty if no text is
     *     built.
     * @param places the place in that text of each change that it has ({@link PlacesOfAText#place})
     * @param holders the occurrence of that text that holds the place of each change, where the
     *     text does not have the place ({@link PlacesOfAText#holder})
     */
    @ValueObject
    record Facts(
        List<Amendment> amendments,
        ActIdentifier amending,
        Language language,
        List<String> latest,
        Map<Amendment, Found> places,
        Map<Amendment, Found> holders) {
      Facts {
        amendments = List.copyOf(amendments);
        latest = List.copyOf(latest);
        places = Map.copyOf(places);
        holders = Map.copyOf(holders);
      }
    }

    @Override
    public List<Amendment> answer(TheChangesOfAnAmendingAct.Facts facts) {
      return facts.amendments().stream()
          .filter(each -> each.act().equals(facts.amending()) && each.changes(facts.language()))
          .sorted(
              Comparator.comparing(change ->
                  Optional.ofNullable(facts.places().get(change))
                      .or(() -> Optional.ofNullable(facts.holders().get(change)))
                      .map(found -> facts.latest().indexOf(found.eIds().getFirst()))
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
   */
  @Kludgement(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-corrigenda-of-an-act")
  static final class TheCorrigendaOfAnAct
      implements Rule<TheCorrigendaOfAnAct.Facts, List<ActIdentifier>> {

    /**
     * The facts that the rule reads.
     *
     * @param corrected the act that the corrigenda correct: the act itself or an amending act
     * @param inTheLanguage the versions of the act in the language. Empty if no version is in the
     *     language.
     * @param versions all the versions of the act
     * @param amendments Cellar's amendments of the act, with the languages of each
     * @param publications how each act that Cellar names was published, with its titles
     * @param language the language of the text
     */
    @ValueObject
    record Facts(
        ActIdentifier corrected,
        List<Version> inTheLanguage,
        List<Version> versions,
        List<Amendment> amendments,
        Map<ActIdentifier, Publication> publications,
        Language language) {
      Facts {
        inTheLanguage = List.copyOf(inTheLanguage);
        versions = List.copyOf(versions);
        amendments = List.copyOf(amendments);
        publications = Map.copyOf(publications);
      }
    }

    @Override
    public List<ActIdentifier> answer(TheCorrigendaOfAnAct.Facts facts) {
      var named = new LinkedHashSet<ActIdentifier>();
      (facts.inTheLanguage().isEmpty() ? facts.versions() : facts.inTheLanguage())
          .forEach(each -> named.addAll(each.integrates()));
      facts.amendments().forEach(each -> named.add(each.act()));
      return named.stream()
          .filter(each -> each.corrected().equals(Optional.of(facts.corrected())))
          .filter(each -> inLanguage(facts.amendments(), each, facts.language()))
          .filter(each ->
              Optional.ofNullable(facts.publications().get(each))
                  .map(publication -> publication.title(facts.language()).isPresent())
                  .orElse(true))
          .sorted(Comparator.comparing(ActIdentifier::celex))
          .toList();
    }
  }

  /**
   * The first text of an amending act is the first text that includes it, and its earlier text is
   * the text before it. Empty if no text includes the act.
   */
  @Kludgement(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-first-text-of-an-amending-act")
  static final class TheFirstTextOfAnAmendingAct
      implements Rule<TheFirstTextOfAnAmendingAct.Facts, Optional<ActOverTime.AmendmentStart>> {

    /**
     * The facts that the rule reads.
     *
     * @param versions the versions of the act in the language, in date order
     * @param including the versions that include the amending act
     */
    @ValueObject
    record Facts(List<Version> versions, Set<Version> including) {
      Facts {
        versions = List.copyOf(versions);
        including = Set.copyOf(including);
      }
    }

    @Override
    public Optional<ActOverTime.AmendmentStart> answer(TheFirstTextOfAnAmendingAct.Facts facts) {
      var versions = facts.versions();
      for (int i = 0; i < versions.size(); i++) {
        var version = versions.get(i);
        if (facts.including().contains(version)) {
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
   */
  @Kludgement(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-occurrences-of-a-change")
  static final class TheOccurrencesOfAChange
      implements Rule<TheOccurrencesOfAChange.Facts, List<String>> {

    /**
     * The facts that the rule reads.
     *
     * @param inTheFirstText the place of the change in the first text of its amending act ({@link
     *     PlacesOfAText#place}). Null if that text does not have it.
     * @param inTheTextBefore the same for the text before the first text
     */
    @ValueObject
    record Facts(@Nullable Found inTheFirstText, @Nullable Found inTheTextBefore) {}

    @Override
    public List<String> answer(TheOccurrencesOfAChange.Facts facts) {
      var found = facts.inTheFirstText() != null ? facts.inTheFirstText() : facts.inTheTextBefore();
      return found == null ? List.of() : found.eIds();
    }
  }

  /**
   * For a change with no tag, the data does not say which act of the version made it: the amending
   * act, or one of the other acts that its first version integrates. Corrigenda do not count.
   */
  @Kludgement(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-other-acts-of-its-version")
  static final class TheOtherActsOfItsVersion
      implements Rule<TheOtherActsOfItsVersion.Facts, List<ActIdentifier>> {

    /**
     * The facts that the rule reads.
     *
     * @param amending the amending act
     * @param first the acts that the first text of the amending act includes
     */
    @ValueObject
    record Facts(ActIdentifier amending, List<ActIdentifier> first) {
      Facts {
        first = List.copyOf(first);
      }
    }

    @Override
    public List<ActIdentifier> answer(TheOtherActsOfItsVersion.Facts facts) {
      return facts.first().stream()
          .filter(each -> !each.corrigendum() && !each.equals(facts.amending()))
          .toList();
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
   */
  @Kludgement(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-amending-acts-between-two-days")
  static final class TheAmendingActsBetweenTwoDays
      implements Rule<TheAmendingActsBetweenTwoDays.Facts, Optional<List<ActIdentifier>>> {

    /**
     * The facts that the rule reads.
     *
     * @param included the acts that each version includes
     * @param earlier the version of the earlier day. Null if the act has no text on that day.
     * @param later the version of the later day. Null if the act has no text on that day.
     * @param daysOfChange the days on which an amending act changes the act, each with its acts
     * @param amendingActs the amending acts of the act
     * @param provision the history of the one provision, or null for the whole act
     */
    @ValueObject
    record Facts(
        Inclusions included,
        @Nullable Version earlier,
        @Nullable Version later,
        SortedMap<LocalDate, List<ActIdentifier>> daysOfChange,
        List<ActIdentifier> amendingActs,
        @Nullable ProvisionHistory provision) {
      Facts {
        var copy = new TreeMap<>(daysOfChange);
        copy.replaceAll((day, acts) -> List.copyOf(acts));
        daysOfChange = Collections.unmodifiableSortedMap(copy);
        amendingActs = List.copyOf(amendingActs);
      }
    }

    @Override
    public Optional<List<ActIdentifier>> answer(TheAmendingActsBetweenTwoDays.Facts facts) {
      var earlier = facts.earlier();
      var later = facts.later();
      if (earlier == null || later == null) {
        return Optional.empty();
      }
      var before = new HashSet<ActIdentifier>();
      var between = new LinkedHashSet<ActIdentifier>();
      for (var version : facts.included().timeline().versions()) {
        var acts = facts.included().of(version);
        if (version.date().isAfter(earlier.date()) && !version.date().isAfter(later.date())) {
          between.addAll(acts);
          facts.daysOfChange().getOrDefault(version.date(), List.of()).stream()
              .filter(before::contains)
              .forEach(between::add);
        }
        before.addAll(acts);
      }
      var changed = facts.provision() == null ? null : Set.copyOf(facts.provision().acts());
      return Optional.of(
          between.stream()
              .filter(facts.amendingActs()::contains)
              .filter(each -> changed == null || changed.contains(each))
              .toList());
    }
  }

  /**
   * The parts of an amending act are its changes, grouped by the day from which they apply, in the
   * order of the days. The changes for which the data gives no one day are one part, and it is
   * last. For example, 2021/255 on 2015/1998.
   */
  @Kludgement(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-parts-of-an-amending-act")
  static final class ThePartsOfAnAmendingAct
      implements Rule<List<Optional<LocalDate>>, List<ThePartsOfAnAmendingAct.Part>> {

    /**
     * The changes that apply from one day.
     *
     * @param from the day. Null for the changes for which the data gives no one day.
     * @param changes how many changes apply from it
     */
    @ValueObject
    record Part(@Nullable LocalDate from, int changes) {}

    /**
     * Returns the parts of an amending act, from the day from which each of its changes applies.
     * The day of a change is empty if the data gives no one day.
     */
    @Override
    public List<Part> answer(List<Optional<LocalDate>> days) {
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

  /**
   * Returns whether {@code amending} can change the text in {@code language}.
   *
   * @param amendments Cellar's amendments of the act, with the languages of each
   */
  static boolean inLanguage(List<Amendment> amendments, ActIdentifier amending, Language language) {
    var own = amendments.stream().filter(each -> each.act().equals(amending)).toList();
    return own.isEmpty()
        || own.stream()
            .anyMatch(each -> each.languages().isEmpty() || each.languages().contains(language));
  }
}
