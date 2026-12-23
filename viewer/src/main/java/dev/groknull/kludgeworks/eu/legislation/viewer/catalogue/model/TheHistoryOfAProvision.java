// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.core.annotation.Order;

/**
 * The rule point "which acts changed one provision of a text". Each type of {@link ProvisionId} has
 * its rule: the title of the act, a deleted provision that the text keeps, or a provision of the
 * text. The first rule that applies gives the answer.
 */
@Kludgement(group = RuleGroup.THE_HISTORY_OF_AN_ACT)
public interface TheHistoryOfAProvision
    extends Rule<TheHistoryOfAProvision.Facts, ProvisionHistory> {

  /**
   * The facts that the rules read.
   *
   * @param act the act itself. It is not in its own history.
   * @param language the language of the text
   * @param provision the provision of the text
   * @param text the tags of the text
   * @param places the place of each change in the text ({@link PlacesOfAText#places})
   * @param amendments Cellar's amendments of the act
   * @param included the acts that the text includes
   * @param order the order of the amending acts, the oldest first
   */
  @ValueObject
  record Facts(
      ActIdentifier act,
      Language language,
      ProvisionId provision,
      TextTags text,
      Supplier<List<PlacedChange>> places,
      List<Amendment> amendments,
      Set<ActIdentifier> included,
      Comparator<ActIdentifier> order) {
    public Facts {
      amendments = List.copyOf(amendments);
      included = Set.copyOf(included);
    }
  }

  /**
   * The title of the act has a history: the changes that Cellar names at the title, and the acts
   * that the text tags in the title. Cellar names the title by the code {@code TIT} alone ({@link
   * Location#isTheTitle}). For example, 2019/2034 replaced the title of Directive 2013/36, from 25
   * December 2019. The history names only acts that the text includes.
   */
  @Order(10)
  @Kludgement(name = "the-history-of-the-title")
  final class TheHistoryOfTheTitle implements TheHistoryOfAProvision {
    @Override
    public boolean supports(Facts facts) {
      return facts.provision() instanceof ProvisionId.Title;
    }

    @Override
    public ProvisionHistory answer(Facts facts) {
      var newestFirst = facts.order().reversed();
      var changes =
          facts.amendments().stream()
              .filter(amendment ->
                  facts.included().contains(amendment.act())
                      && amendment.changes(facts.language())
                      && amendment.location().isTheTitle())
              .sorted(Comparator.comparing(Amendment::act, newestFirst))
              .toList();
      var tagging = tagging(facts.act(), facts.text().title(), changes, newestFirst);
      return new ProvisionHistory(
          facts.provision(),
          historyActs(changes, tagging, newestFirst),
          changes,
          tagging,
          List.of());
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
   */
  @Order(20)
  @Kludgement(name = "the-history-of-a-deleted-provision")
  final class TheHistoryOfADeletedProvision implements TheHistoryOfAProvision {
    @Override
    public boolean supports(Facts facts) {
      return facts.provision() instanceof ProvisionId.Deleted;
    }

    @Override
    public ProvisionHistory answer(Facts facts) {
      var newestFirst = facts.order().reversed();
      var eId = ((ProvisionId.Deleted) facts.provision()).eId();
      var language = facts.language();
      var places = facts.places().get();
      var live = facts.text().live(eId);
      var changes =
          places.stream()
              .filter(each ->
                  facts.included().contains(each.change().act()) && each.change().changes(language))
              .filter(each ->
                  each.place().eIds().contains(eId)
                      && (!live || each.place().keptDeletions().contains(eId)))
              .map(PlacedChange::change)
              .sorted(Comparator.comparing(Amendment::act, newestFirst))
              .toList();
      var named = changes.stream().map(Amendment::act).collect(Collectors.toUnmodifiableSet());
      var deletions =
          facts.text().deletedOccurrences().entrySet().stream()
              .filter(each -> each.getValue().contains(eId))
              .map(Map.Entry::getKey)
              .filter(each -> !each.equals(facts.act()) && !named.contains(each))
              .sorted(newestFirst)
              .map(deleting ->
                  new ProvisionHistory.Deletion(deleting, around(places, deleting, eId, language)))
              .toList();
      return new ProvisionHistory(
          facts.provision(),
          historyActs(
              changes,
              deletions.stream().map(ProvisionHistory.Deletion::act).toList(),
              newestFirst),
          changes,
          List.of(),
          deletions);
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
  @Order(30)
  @Kludgement(name = "the-history-of-a-provision")
  final class TheHistoryOfAProvisionRule implements TheHistoryOfAProvision {
    @Override
    public ProvisionHistory answer(Facts facts) {
      var newestFirst = facts.order().reversed();
      var occurrence = ((ProvisionId.Occurrence) facts.provision()).eId();
      var changes =
          facts.places().get().stream()
              .filter(each ->
                  facts.included().contains(each.change().act())
                      && each.change().changes(facts.language()))
              .filter(each -> {
                var live = each.place().live();
                return live.contains(occurrence)
                    || (!each.place().within()
                        && live.stream().anyMatch(holder -> Amended.in(occurrence, holder)));
              })
              .map(PlacedChange::change)
              .sorted(Comparator.comparing(Amendment::act, newestFirst))
              .toList();
      var tagging = tagging(facts.act(), facts.text().tagsOf(occurrence), changes, newestFirst);
      return new ProvisionHistory(
          facts.provision(),
          historyActs(changes, tagging, newestFirst),
          changes,
          tagging,
          List.of());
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
