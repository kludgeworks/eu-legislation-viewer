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
 * The metarule of the feature "The history of an act".
 *
 * @param act the act itself. It is not in its own history.
 * @param amendments Cellar's amendments of the act. Only the rule of the title reads them.
 * @param places the place of each change in the text ({@link PlacesOfAText#places})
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
   * The amending acts are in no order.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-amending-acts-of-an-act"
   * }
   *
   * @param inTheLanguage the versions of the act in the language ({@link TheVersions#versions}).
   *     Empty if no version is in the language.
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
   * An act for which Cellar gives no day of publication is last.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-order-of-the-amending-acts"
   * }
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
   * A change whose place the latest text does not have, and that no occurrence of that text holds,
   * is after the others.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-changes-of-an-amending-act"
   * }
   *
   * @param amendments Cellar's amendments of the act, in the order of the data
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
   * The corrigenda are in the order of their numbers.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-corrigenda-of-an-act"
   * }
   *
   * @param corrected the act that the corrigenda correct: the act itself or an amending act
   * @param inTheLanguage the versions of the act in the language. Empty if no version is in the
   *     language.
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
   * {@snippet
   *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-first-text-of-an-amending-act"
   * }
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
   * {@snippet
   *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-last-amending-act-in-a-text"
   * }
   *
   * @param amending the amending acts of {@code act}, in their order
   * @param included the acts that a version of {@code act} includes
   */
  record TheLastAmendingActInAText(
      ActIdentifier act, List<ActIdentifier> amending, Set<ActIdentifier> included)
      implements Rule<ActIdentifier> {

    TheLastAmendingActInAText {
      amending = List.copyOf(amending);
      included = Set.copyOf(included);
    }

    @Override
    public ActIdentifier answer() {
      return amending.reversed().stream().filter(included::contains).findFirst().orElse(act);
    }
  }

  /**
   * {@snippet
   *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-text-of-the-act-as-adopted"
   * }
   *
   * @param versions the versions of the act in the language, in date order
   */
  record TheTextOfTheActAsAdopted(List<Version> versions)
      implements Rule<Optional<ActOverTime.AmendmentStart>> {

    TheTextOfTheActAsAdopted {
      versions = List.copyOf(versions);
    }

    @Override
    public Optional<ActOverTime.AmendmentStart> answer() {
      return versions.stream()
          .filter(version -> version.kind() == Version.Kind.ORIGINAL)
          .findFirst()
          .map(original -> new ActOverTime.AmendmentStart(null, original));
    }
  }

  /**
   * {@snippet
   *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-occurrences-of-a-change"
   * }
   *
   * @param inTheFirstText the place of the change in the first text of its amending act ({@link
   *     PlacesOfAText#place}). Null if that text does not have it.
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
   * {@snippet
   *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-other-acts-of-its-version"
   * }
   *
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
   * {@snippet
   *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-amending-acts-between-two-days"
   * }
   *
   * @param earlier the version of the earlier day. Null if the act has no text on that day.
   * @param later the version of the later day. Null if the act has no text on that day.
   * @param daysOfChange the days on which an amending act changes the act, each with its acts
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
   * {@snippet
   *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-parts-of-an-amending-act"
   * }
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
