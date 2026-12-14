// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outlined;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The occurrences of the text of a version in a language, and the tags of the text, by act. A
 * consolidated text tags the wording that an act gave, with the act. For example, the version of
 * 2015/1998 of 7 June 2017 tags point 4.1.3.3 of its annex with 2017/815. The content module reads
 * the tags ({@link Tagging}). This record only finds them by act.
 *
 * @param eIds the eIds of the occurrences of the text, in document order. A {@link Location} is
 *     found among them.
 * @param occurrences the occurrences that each act tags, by their eIds. The text keeps these
 *     occurrences: they are not deleted.
 * @param deletedOccurrences the occurrences that each act deleted, and that the text keeps as kept
 *     deletions, by their eIds
 * @param named the acts that the text tags anywhere: at an occurrence, at a deleted occurrence, at
 *     its title or elsewhere
 * @param takenFromAround the occurrences without tags of their own that take the tags of each act
 *     from an occurrence around them ({@link Tagging#tagsOf}), by their eIds
 * @param insertedWhole the occurrences that each act inserted whole, by their eIds: a tag on the
 *     occurrence itself, or a tag that it takes from an occurrence around it that the act inserted
 *     whole. An occurrence takes a tag from around it only if it has no tags of its own. Thus an
 *     occurrence with a tag of its own, in an occurrence that an act inserted whole, is not here
 *     for that act. A tag of words that an act inserted in the occurrence is not one.
 * @param title the acts that the text tags in the title of the act
 */
@ValueObject
public record TextTags(
    List<String> eIds,
    Map<ActIdentifier, Set<String>> occurrences,
    Map<ActIdentifier, Set<String>> deletedOccurrences,
    Set<ActIdentifier> named,
    Map<ActIdentifier, Set<String>> takenFromAround,
    Map<ActIdentifier, Set<String>> insertedWhole,
    Set<ActIdentifier> title) {

  public TextTags {
    eIds = List.copyOf(eIds);
    occurrences = copy(occurrences);
    deletedOccurrences = copy(deletedOccurrences);
    named = Set.copyOf(named);
    takenFromAround = copy(takenFromAround);
    insertedWhole = copy(insertedWhole);
    title = Set.copyOf(title);
  }

  /** Returns the tags of an outlined text, by act. */
  public static TextTags of(Outlined outlined) {
    return of(outlined.outline().eIds(), outlined.tags());
  }

  /** Returns the tags of a text with no occurrences and no tags. */
  public static TextTags empty() {
    return of(List.of(), Tagging.none());
  }

  /**
   * Returns the tags of a text, by act. A tag whose act is not a CELEX number is left out.
   *
   * @param eIds the eIds of the occurrences of the text, in document order ({@code Outline#eIds})
   * @param tagging the tags of the text, as the content module reads them
   */
  public static TextTags of(List<String> eIds, Tagging tagging) {
    var title = acts(tagging.title());
    var named = new HashSet<>(title);
    named.addAll(acts(tagging.elsewhere()));
    var occurrences = byAct(tagging.occurrences());
    var deletedOccurrences = byAct(tagging.deletedOccurrences());
    named.addAll(occurrences.keySet());
    named.addAll(deletedOccurrences.keySet());
    var takenFromAround = new HashMap<ActIdentifier, Set<String>>();
    var insertedWhole = new HashMap<ActIdentifier, Set<String>>();
    for (var eId : eIds) {
      var tags = tagging.tagsOf(eId);
      tags.tags().stream()
          .filter(tag -> tag.whole() && tag.modification() == Modification.INSERTED)
          .map(Tag::act)
          .filter(ActIdentifier::isCelex)
          .forEach(act ->
              insertedWhole.computeIfAbsent(new ActIdentifier(act), _ -> new HashSet<>()).add(eId));
      if (tags.takenFrom() != null) {
        tags.tags().stream()
            .map(Tag::act)
            .filter(ActIdentifier::isCelex)
            .forEach(act ->
                takenFromAround
                    .computeIfAbsent(new ActIdentifier(act), _ -> new HashSet<>())
                    .add(eId));
      }
    }
    return new TextTags(
        eIds, occurrences, deletedOccurrences, named, takenFromAround, insertedWhole, title);
  }

  /**
   * Returns the acts of {@code tags}, each one time. A tag whose act is not a CELEX number is left
   * out.
   */
  private static Set<ActIdentifier> acts(List<Tag> tags) {
    return tags.stream()
        .map(Tag::act)
        .filter(ActIdentifier::isCelex)
        .map(ActIdentifier::new)
        .collect(Collectors.toUnmodifiableSet());
  }

  /** Returns the eIds of the occurrences that {@code act} tags. */
  public Set<String> occurrencesOf(ActIdentifier act) {
    return occurrences.getOrDefault(act, Set.of());
  }

  /**
   * Returns the eIds of the deleted occurrences that {@code act} deleted, and that the text keeps.
   */
  public Set<String> deletedOccurrencesOf(ActIdentifier act) {
    return deletedOccurrences.getOrDefault(act, Set.of());
  }

  /**
   * Returns the eIds of the places that {@code act} tags: the occurrences that it tags, and the
   * deleted occurrences that it deleted.
   */
  public Set<String> placesOf(ActIdentifier act) {
    var places = new HashSet<>(occurrencesOf(act));
    places.addAll(deletedOccurrencesOf(act));
    return places;
  }

  /**
   * Returns whether the text keeps a deleted provision at {@code eId}: an act deleted the
   * occurrence, and the text keeps it as a kept deletion with the tag of that act.
   */
  public boolean keeps(String eId) {
    return deletedOccurrences.values().stream().anyMatch(each -> each.contains(eId));
  }

  /**
   * Returns whether the text has the live occurrence {@code eId}: an occurrence that is not a
   * deleted provision that the text keeps, and that is not in one. The eIds of the text are also
   * those of its kept deletions. A live occurrence with the eId of a kept deletion came after the
   * deletion, so the act that inserted it tags it ({@link #tagging}). For example, the text of
   * 2015/1998 of 22 March 2026 keeps point 6.1.3 of its annex, deleted by 2019/103, and has the
   * point 6.1.3 that 2022/1174 inserted. The text of 2018/2019 of 23 June 2025 keeps Article 2,
   * deleted by 2019/2072, and has no live Article 2.
   */
  public boolean live(String eId) {
    if (!eIds.contains(eId)) {
      return false;
    }
    var holders = new ArrayList<String>();
    holders.add(eId);
    for (var at = eId.lastIndexOf('/'); at > 0; at = eId.lastIndexOf('/', at - 1)) {
      holders.add(eId.substring(0, at));
    }
    return holders.stream().noneMatch(each -> keeps(each) && tagging(each).isEmpty());
  }

  /**
   * Returns whether the text has {@code provision}: a live occurrence ({@link #live}), a deleted
   * provision that it keeps ({@link #keeps}), or the title, which each text has.
   */
  public boolean has(ProvisionId provision) {
    return switch (provision) {
      case ProvisionId.Occurrence(var eId) -> live(eId);
      case ProvisionId.Deleted(var eId) -> keeps(eId);
      case ProvisionId.Title _ -> true;
    };
  }

  /** Returns the acts that tag the occurrence {@code eId} itself: its own tags. */
  public Set<ActIdentifier> tagging(String eId) {
    return acts(occurrences, eId);
  }

  /**
   * Returns the acts of the tags of the occurrence {@code eId}, as the content module gives them
   * ({@link Tagging#tagsOf}): its own tags, or the tags that it takes from around it. An occurrence
   * that takes tags from around it has no own tags.
   */
  public Set<ActIdentifier> tagsOf(String eId) {
    var acts = new HashSet<>(tagging(eId));
    acts.addAll(acts(takenFromAround, eId));
    return Set.copyOf(acts);
  }

  private static Set<ActIdentifier> acts(Map<ActIdentifier, Set<String>> byAct, String eId) {
    return byAct.entrySet().stream()
        .filter(each -> each.getValue().contains(eId))
        .map(Map.Entry::getKey)
        .collect(Collectors.toUnmodifiableSet());
  }

  /** Returns the acts that inserted the occurrence {@code eId} whole ({@link #insertedWhole}). */
  public Set<ActIdentifier> insertedWhole(String eId) {
    return acts(insertedWhole, eId);
  }

  /** Returns whether the text tags {@code act} anywhere. */
  public boolean names(ActIdentifier act) {
    return named.contains(act);
  }

  /** Returns the occurrences that each act tags, by act, from the tags of each occurrence. */
  private static Map<ActIdentifier, Set<String>> byAct(Map<String, List<Tag>> tags) {
    var byAct = new HashMap<ActIdentifier, Set<String>>();
    tags.forEach((eId, each) ->
        each.stream()
            .map(Tag::act)
            .filter(ActIdentifier::isCelex)
            .forEach(act ->
                byAct.computeIfAbsent(new ActIdentifier(act), _ -> new HashSet<>()).add(eId)));
    return byAct;
  }

  private static Map<ActIdentifier, Set<String>> copy(Map<ActIdentifier, Set<String>> byAct) {
    return byAct.entrySet().stream()
        .collect(
            Collectors.toUnmodifiableMap(Map.Entry::getKey, each -> Set.copyOf(each.getValue())));
  }
}
