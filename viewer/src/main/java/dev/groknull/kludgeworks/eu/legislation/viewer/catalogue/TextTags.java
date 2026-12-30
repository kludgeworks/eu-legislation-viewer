// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outlined;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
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
 * @param live the eIds of the occurrences that are not a kept deletion and are not in one ({@link
 *     Outline#live})
 * @param occurrences the occurrences that each act tags, by their eIds. The text keeps these
 *     occurrences: they are not deleted.
 * @param deletedOccurrences the occurrences that each act deleted, and that the text keeps as kept
 *     deletions, by their eIds
 * @param named the acts that the text tags anywhere: at an occurrence, at a deleted occurrence, at
 *     its title or elsewhere
 * @param takenFromAround the occurrences without tags of their own that take the tags of each act
 *     from an occurrence that holds them ({@link Tagging#tagsOf}), by their eIds
 * @param insertedWhole the occurrences that each act inserted whole, by their eIds: a tag on the
 *     occurrence itself, or a tag from an occurrence that holds it and that the act inserted whole.
 *     An occurrence takes such a tag only if it has no tags of its own. Thus an occurrence with a
 *     tag of its own, in an occurrence that an act inserted whole, is not here for that act. A tag
 *     of words that an act inserted in the occurrence is not one.
 * @param title the acts that the text tags in the title of the act
 */
@ValueObject
public record TextTags(
    List<String> eIds,
    Set<String> live,
    Map<ActIdentifier, Set<String>> occurrences,
    Map<ActIdentifier, Set<String>> deletedOccurrences,
    Set<ActIdentifier> named,
    Map<ActIdentifier, Set<String>> takenFromAround,
    Map<ActIdentifier, Set<String>> insertedWhole,
    Set<ActIdentifier> title) {

  public TextTags {
    eIds = List.copyOf(eIds);
    live = Set.copyOf(live);
    occurrences = Map.copyOf(copy(occurrences));
    deletedOccurrences = Map.copyOf(copy(deletedOccurrences));
    named = Set.copyOf(named);
    takenFromAround = Map.copyOf(copy(takenFromAround));
    insertedWhole = Map.copyOf(copy(insertedWhole));
    title = Set.copyOf(title);
  }

  /** Returns the tags of an outlined text, by act. */
  public static TextTags of(Outlined outlined) {
    return of(outlined.outline(), outlined.tags());
  }

  /**
   * Returns the tags of a text, by act. A tag whose act is not a CELEX number is left out.
   *
   * @param outline the outline of the text: the eIds of its occurrences, in document order, and its
   *     live eIds
   * @param tagging the tags of the text, as the content module reads them
   */
  public static TextTags of(Outline outline, Tagging tagging) {
    var eIds = outline.eIds();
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
        eIds,
        outline.live(),
        occurrences,
        deletedOccurrences,
        named,
        takenFromAround,
        insertedWhole,
        title);
  }

  /** Returns the tags of a text with no occurrences and no tags. */
  public static TextTags empty() {
    return of(Outline.empty(), Tagging.none());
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

  private static Set<ActIdentifier> acts(Map<ActIdentifier, Set<String>> byAct, String eId) {
    return byAct.entrySet().stream()
        .filter(each -> each.getValue().contains(eId))
        .map(Map.Entry::getKey)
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
   * Returns whether the text has the live occurrence {@code eId}: an occurrence with that eId that
   * is not a kept deletion and is not in one ({@link Outline#live}). For example, the text of
   * 752/1993 of 1 July 2004 keeps Article 10, deleted by 1526/1998, and has the live Article 10
   * that 1526/1998 inserted. The text of 2018/2019 of 23 June 2025 keeps Article 2, deleted by
   * 2019/2072, and has no live Article 2.
   */
  public boolean live(String eId) {
    return live.contains(eId);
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
