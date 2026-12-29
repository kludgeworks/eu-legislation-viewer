// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.HistoryLink;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Which acts changed one provision of a text. Each type of {@link ProvisionId} has its rule: the
 * title of the act ({@link TheHistoryOfTheTitle}), a deleted provision that the text keeps ({@link
 * TheHistoryOfADeletedProvision}), or a provision of the text ({@link TheHistoryOfAProvisionRule}).
 * The first rule that applies gives the answer. Each rule reads these facts, or some of them:
 *
 * <ul>
 *   <li>{@code act}: the act itself. It is not in its own history.
 *   <li>{@code language}: the language of the text
 *   <li>{@code provision}: the provision of the text
 *   <li>{@code text}: the tags of the text
 *   <li>{@code places}: the place of each change in the text ({@link PlacesOfAText#places})
 *   <li>{@code amendments}: Cellar's amendments of the act
 *   <li>{@code included}: the acts that the text includes
 *   <li>{@code order}: the order of the amending acts, the oldest first
 * </ul>
 */
public final class TheHistoryOfAProvision {

  private TheHistoryOfAProvision() {}

  /**
   * Returns whether {@code amending} can change the text in {@code language}. The rules of the
   * history of an act and of the text and the law on a day read it.
   */
  static boolean inLanguage(List<Amendment> amendments, ActIdentifier amending, Language language) {
    var own = amendments.stream().filter(each -> each.act().equals(amending)).toList();
    return own.isEmpty()
        || own.stream()
            .anyMatch(each -> each.languages().isEmpty() || each.languages().contains(language));
  }

  /**
   * Cellar names the title by the code {@code TIT} alone ({@link Location#isTheTitle}).
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-history-of-the-title"
   * }
   */
  record TheHistoryOfTheTitle(
      ActIdentifier act,
      Language language,
      ProvisionId provision,
      TextTags text,
      List<Amendment> amendments,
      Set<ActIdentifier> included,
      Comparator<ActIdentifier> order)
      implements Rule<Optional<ProvisionHistory>> {

    TheHistoryOfTheTitle {
      amendments = List.copyOf(amendments);
      included = Set.copyOf(included);
    }

    @Override
    public Optional<ProvisionHistory> answer() {
      if (!(provision instanceof ProvisionId.Title)) {
        return Optional.empty();
      }
      var newestFirst = order.reversed();
      var changes =
          amendments.stream()
              .filter(amendment ->
                  included.contains(amendment.act())
                      && amendment.changes(language)
                      && amendment.location().isTheTitle())
              .sorted(Comparator.comparing(Amendment::act, newestFirst))
              .toList();
      var tagging = tagging(act, text.title(), changes, newestFirst);
      return Optional.of(
          new ProvisionHistory(
              provision,
              historyActs(changes, tagging, newestFirst),
              changes,
              tagging,
              List.of(),
              Map.of()));
    }
  }

  /**
   * If the text does not have the place of a change that gives the day of the deletion, the
   * provision of the text that holds that place counts.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-history-of-a-deleted-provision"
   * }
   */
  record TheHistoryOfADeletedProvision(
      ActIdentifier act,
      Language language,
      ProvisionId provision,
      TextTags text,
      Supplier<List<PlacedChange>> places,
      Set<ActIdentifier> included,
      Comparator<ActIdentifier> order)
      implements Rule<Optional<ProvisionHistory>> {

    TheHistoryOfADeletedProvision {
      included = Set.copyOf(included);
    }

    @Override
    public Optional<ProvisionHistory> answer() {
      if (!(provision instanceof ProvisionId.Deleted deleted)) {
        return Optional.empty();
      }
      var newestFirst = order.reversed();
      var eId = deleted.eId();
      var placed = places.get();
      var live = text.live(eId);
      var changes =
          placed.stream()
              .filter(
                  each -> included.contains(each.change().act()) && each.change().changes(language))
              .filter(each ->
                  each.place().eIds().contains(eId)
                      && (!live || each.place().keptDeletions().contains(eId)))
              .map(PlacedChange::change)
              .sorted(Comparator.comparing(Amendment::act, newestFirst))
              .toList();
      var named = changes.stream().map(Amendment::act).collect(Collectors.toUnmodifiableSet());
      var deletions =
          text.deletedOccurrences().entrySet().stream()
              .filter(each -> each.getValue().contains(eId))
              .map(Map.Entry::getKey)
              .filter(each -> !each.equals(act) && !named.contains(each))
              .sorted(newestFirst)
              .map(deleting ->
                  new ProvisionHistory.Deletion(deleting, around(placed, deleting, eId, language)))
              .toList();
      return Optional.of(
          new ProvisionHistory(
              provision,
              historyActs(
                  changes,
                  deletions.stream().map(ProvisionHistory.Deletion::act).toList(),
                  newestFirst),
              changes,
              List.of(),
              deletions,
              Map.of()));
    }
  }

  /**
   * A change whose place is a deleted provision that the text keeps is not a change of a live
   * provision with the same number.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-history-of-a-provision"
   * }
   */
  record TheHistoryOfAProvisionRule(
      ActIdentifier act,
      Language language,
      ProvisionId provision,
      TextTags text,
      Supplier<List<PlacedChange>> places,
      Set<ActIdentifier> included,
      Comparator<ActIdentifier> order)
      implements Rule<ProvisionHistory> {

    TheHistoryOfAProvisionRule {
      included = Set.copyOf(included);
    }

    @Override
    public ProvisionHistory answer() {
      var newestFirst = order.reversed();
      var occurrence = ((ProvisionId.Occurrence) provision).eId();
      var counted =
          places.get().stream()
              .filter(
                  each -> included.contains(each.change().act()) && each.change().changes(language))
              .toList();
      var own =
          counted.stream()
              .filter(each -> each.place().live().contains(occurrence))
              .map(each -> each.change().act())
              .collect(Collectors.toUnmodifiableSet());
      var holders =
          counted.stream()
              .filter(each -> !own.contains(each.change().act()))
              .flatMap(each ->
                  holder(each, occurrence).map(eId -> Map.entry(each.change().act(), eId)).stream())
              .collect(
                  Collectors.toMap(
                      Map.Entry::getKey,
                      Map.Entry::getValue,
                      (one, other) -> one.length() >= other.length() ? one : other));
      var changes =
          counted.stream()
              .filter(each ->
                  each.place().live().contains(occurrence) || holder(each, occurrence).isPresent())
              .map(PlacedChange::change)
              .sorted(Comparator.comparing(Amendment::act, newestFirst))
              .toList();
      var tagging = tagging(act, text.tagsOf(occurrence), changes, newestFirst);
      return new ProvisionHistory(
          provision,
          historyActs(changes, tagging, newestFirst),
          changes,
          tagging,
          List.of(),
          holders);
    }
  }

  /**
   * The acts of a history are in the same order for each provision of a text, so two histories that
   * name the same acts are equal lists.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-link-to-a-history"
   * }
   *
   * @param acts the acts that the history of the provision names
   * @param itself the acts that Cellar names a change of at the provision itself, or in a part of
   *     it that the text does not number
   * @param holder the acts that the history of the provision that holds it names. Null if no
   *     provision of the text holds it.
   */
  record TheLinkToAHistory(
      List<ActIdentifier> acts, List<ActIdentifier> itself, @Nullable List<ActIdentifier> holder)
      implements Rule<HistoryLink> {

    TheLinkToAHistory {
      acts = List.copyOf(acts);
      itself = List.copyOf(itself);
      holder = holder == null ? null : List.copyOf(holder);
    }

    @Override
    public HistoryLink answer() {
      if (acts.isEmpty()) {
        return HistoryLink.NONE;
      }
      return itself.isEmpty() && acts.equals(holder) ? HistoryLink.OPENS : HistoryLink.SHOWN;
    }
  }

  /** Returns the nearest occurrence of the place of {@code each} that holds {@code occurrence}. */
  private static Optional<String> holder(PlacedChange each, String occurrence) {
    return each.place().within()
        ? Optional.empty()
        : each.place().live().stream()
            .filter(eId -> Amended.in(occurrence, eId))
            .max(Comparator.comparingInt(String::length));
  }

  /**
   * Returns the changes of {@code deleting} at the places that hold the deleted provision {@code
   * eId}. If no such place is in the text, it returns the changes at the occurrences that hold a
   * place that the text does not have.
   */
  private static List<Amendment> around(
      List<PlacedChange> places, ActIdentifier deleting, String eId, Language language) {
    var holding =
        places.stream()
            .filter(each -> each.change().act().equals(deleting) && each.change().changes(language))
            .filter(
                each -> each.place().live().stream().anyMatch(holder -> Amended.in(eId, holder)))
            .toList();
    var exact = holding.stream().filter(each -> !each.place().within()).toList();
    return (exact.isEmpty() ? holding : exact).stream().map(PlacedChange::change).toList();
  }

  /**
   * Returns the acts of {@code tags} that have no change in {@code changes}, newest first. The act
   * itself is left out.
   */
  private static List<ActIdentifier> tagging(
      ActIdentifier act,
      Collection<ActIdentifier> tags,
      List<Amendment> changes,
      Comparator<ActIdentifier> newestFirst) {
    var named = changes.stream().map(Amendment::act).collect(Collectors.toUnmodifiableSet());
    return tags.stream()
        .filter(each -> !each.equals(act) && !named.contains(each))
        .sorted(newestFirst)
        .toList();
  }

  /** Returns the acts of the changes and tags, each one time, newest first. */
  private static List<ActIdentifier> historyActs(
      List<Amendment> changes, List<ActIdentifier> tags, Comparator<ActIdentifier> newestFirst) {
    var acts = new HashSet<>(tags);
    changes.forEach(change -> acts.add(change.act()));
    return acts.stream().sorted(newestFirst).toList();
  }
}
