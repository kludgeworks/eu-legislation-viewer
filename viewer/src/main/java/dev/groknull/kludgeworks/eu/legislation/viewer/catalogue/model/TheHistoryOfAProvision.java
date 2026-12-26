// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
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
   *
   * @param amendments Cellar's amendments of the act, with the languages of each
   */
  static boolean inLanguage(List<Amendment> amendments, ActIdentifier amending, Language language) {
    var own = amendments.stream().filter(each -> each.act().equals(amending)).toList();
    return own.isEmpty()
        || own.stream()
            .anyMatch(each -> each.languages().isEmpty() || each.languages().contains(language));
  }

  /**
   * The title of the act has a history: the changes that Cellar names at the title, and the acts
   * that the text tags in the title. Cellar names the title by the code {@code TIT} alone ({@link
   * Location#isTheTitle}). For example, 2019/2034 replaced the title of Directive 2013/36, from 25
   * December 2019. The history names only acts that the text includes. The answer is empty for a
   * provision that is not the title.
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
              provision, historyActs(changes, tagging, newestFirst), changes, tagging, List.of()));
    }
  }

  /**
   * The history of a deleted provision that the text keeps is its own history: the changes whose
   * place is the deleted provision ({@link PlacesOfAText#places}). Where the text has no live
   * provision at its number, each change at that number is a change of the deleted provision. For
   * example, the text of 2015/1998 of 22 March 2026 has only the deleted point 6.8.1.7, which
   * 2026/449 deleted, and its history also has the changes of 2021/255 and 2020/910 at that point.
   * The history names only acts that the text includes. The newest act is first.
   *
   * <p>The text tags the deleted provision with the act that deleted it. Where Cellar has no change
   * of that act at the deleted provision, the act deleted it, as its tag says. The day of the
   * deletion is the day of the changes of that act at the provisions that hold the deleted
   * provision. For example, 810/2009 deleted point (b) of Article 4(1) of 767/2008. Cellar names an
   * amendment of 810/2009 at Article 4(1), from 5 April 2010, and no change at point (b). If the
   * text does not have a place of such a change, the provision of the text that holds that place
   * counts. For example, Cellar names a deletion of 2025/920 at the text of appendix 3-B of the
   * annex of 2015/1998, from 21 May 2025.
   *
   * <p>The answer is empty for a provision that is not a deleted provision that the text keeps.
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
              deletions));
    }
  }

  /**
   * The acts that changed one provision of the text: the acts with a change at it, at a part of it
   * that the text does not number, or at an occurrence that holds it, and the acts that the text
   * tags it with. The place of a change is its place by the rules of places ({@link
   * PlacesOfAText#places}): a change whose place is a deleted provision that the text keeps is not
   * a change of a live provision with the same number. The history names only acts that the text
   * includes. Each act counts once. The newest act is first.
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
      var changes =
          places.get().stream()
              .filter(
                  each -> included.contains(each.change().act()) && each.change().changes(language))
              .filter(each -> {
                var live = each.place().live();
                return live.contains(occurrence)
                    || (!each.place().within()
                        && live.stream().anyMatch(holder -> Amended.in(occurrence, holder)));
              })
              .map(PlacedChange::change)
              .sorted(Comparator.comparing(Amendment::act, newestFirst))
              .toList();
      var tagging = tagging(act, text.tagsOf(occurrence), changes, newestFirst);
      return new ProvisionHistory(
          provision, historyActs(changes, tagging, newestFirst), changes, tagging, List.of());
    }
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
