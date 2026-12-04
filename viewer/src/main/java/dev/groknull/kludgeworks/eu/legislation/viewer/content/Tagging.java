// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import dev.groknull.kludgeworks.eu.legislation.rules.BusinessRule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.SequencedSet;
import java.util.stream.Collectors;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The tags of a text, by the part of the text that each tag is on. Each tag of the text is in one
 * of the four parts. In each part, each tag is there one time, in the order of the text.
 *
 * <p>A consolidated text tags the wording that an act gave, with the act. For example, the text of
 * 2015/1998 of 22 March 2026 tags point 6.8.3.1 of its annex with 2017/815, which replaced it, and
 * with 2022/1174, which deleted words in it.
 *
 * @param occurrences the own tags of each occurrence of the text that has an eId, by its eId. These
 *     are the tags on the occurrence and on its parts that have no eId: its blocks, its rows, its
 *     paragraphs without a number, its words, and its kept deletions of words. The tags of an
 *     occurrence in it are not its own tags. A kept deletion that holds an occurrence is not a part
 *     of it. An occurrence without tags is left out.
 * @param deletedOccurrences the tags of the kept deletions that hold occurrences, by the eId of
 *     each outermost occurrence in them. These are the tags of the act that deleted the occurrence.
 *     For example, the text of 2015/1998 of 22 March 2026 keeps point 6.1.3 of its annex, deleted
 *     by 2019/103, before the point 6.1.3 that 2022/1174 inserted.
 * @param title the tags in the title of the act
 * @param elsewhere the other tags of the text: the tags in a part that is not an occurrence and not
 *     the title, for example a deleted footnote or the conclusions, and the tags in an occurrence
 *     that a kept deletion holds
 */
@ValueObject
public record Tagging(
    Map<String, List<Tag>> occurrences,
    Map<String, List<Tag>> deletedOccurrences,
    List<Tag> title,
    List<Tag> elsewhere) {

  public Tagging {
    occurrences = copy(occurrences);
    deletedOccurrences = copy(deletedOccurrences);
    title = List.copyOf(title);
    elsewhere = List.copyOf(elsewhere);
  }

  /** Returns the tagging of a text that has no tags. */
  public static Tagging none() {
    return new Tagging(Map.of(), Map.of(), List.of(), List.of());
  }

  /**
   * Returns the tags of {@code text}, by the part of the text that each tag is on.
   *
   * @param text the element of a text, {@code legalText}
   */
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "the-history-of-a-provision",
      revision = 2)
  public static Tagging of(Element text) {
    var reading = new Reading();
    reading.read(text, null, false);
    return new Tagging(
        lists(reading.occurrences),
        reading.deletedOccurrences,
        List.copyOf(reading.title),
        List.copyOf(reading.elsewhere));
  }

  private static Map<String, List<Tag>> copy(Map<String, List<Tag>> tags) {
    return tags.entrySet().stream()
        .collect(
            Collectors.toUnmodifiableMap(Map.Entry::getKey, each -> List.copyOf(each.getValue())));
  }

  private static Map<String, List<Tag>> lists(Map<String, SequencedSet<Tag>> tags) {
    var lists = new LinkedHashMap<String, List<Tag>>();
    tags.forEach((eId, each) -> lists.put(eId, List.copyOf(each)));
    return lists;
  }

  /** The tags of a text while it is read. */
  private static final class Reading {
    final Map<String, SequencedSet<Tag>> occurrences = new LinkedHashMap<>();
    final Map<String, List<Tag>> deletedOccurrences = new LinkedHashMap<>();
    final SequencedSet<Tag> title = new LinkedHashSet<>();
    final SequencedSet<Tag> elsewhere = new LinkedHashSet<>();

    /**
     * Reads the children of {@code element}. {@code occurrence} is the eId of the nearest
     * occurrence around them, or null for none. {@code inTitle} is true in the title of the act.
     */
    void read(Element element, @Nullable String occurrence, boolean inTitle) {
      var isOccurrence = occurrence != null && occurrence.equals(eId(element));
      for (var child : element.children()) {
        if (child.name().equals("deleted") && holdsOccurrences(child)) {
          keptDeletion(child);
          continue;
        }
        var tag = tag(child, isOccurrence);
        if (tag != null) {
          (occurrence != null
                  ? occurrences.computeIfAbsent(occurrence, each -> new LinkedHashSet<>())
                  : inTitle ? title : elsewhere)
              .add(tag);
        }
        var eId = eId(child);
        read(child, eId != null ? eId : occurrence, inTitle || child.name().equals("preface"));
      }
    }

    /**
     * Reads a kept deletion that holds occurrences. Its tags go to each outermost occurrence in it.
     * The tags in such an occurrence are elsewhere.
     */
    private void keptDeletion(Element deletion) {
      SequencedSet<Tag> tags = new LinkedHashSet<>();
      var own = tag(deletion, false);
      if (own != null) {
        tags.add(own);
      }
      for (var child : deletion.children()) {
        var tag = child.name().equals("tag") ? tag(child, true) : null;
        if (tag != null) {
          tags.add(tag);
        }
      }
      var deleting = List.copyOf(tags);
      for (var child : deletion.children()) {
        if (!child.name().equals("tag")) {
          deleted(child, deleting);
        }
      }
    }

    /**
     * Gives {@code tags} to {@code element} if it is an occurrence, else to each outermost
     * occurrence in it. The first kept deletion of an eId counts. The other tags in {@code element}
     * are elsewhere.
     */
    private void deleted(Element element, List<Tag> tags) {
      var eId = eId(element);
      if (eId != null) {
        deletedOccurrences.putIfAbsent(eId, tags);
        inside(element);
        return;
      }
      var tag = tag(element, false);
      if (tag != null) {
        elsewhere.add(tag);
      }
      element.children().forEach(child -> deleted(child, tags));
    }

    /** Puts each tag in {@code element}, at any depth, elsewhere. */
    private void inside(Element element) {
      var isOccurrence = eId(element) != null;
      for (var child : element.children()) {
        var tag = tag(child, isOccurrence);
        if (tag != null) {
          elsewhere.add(tag);
        }
        inside(child);
      }
    }

    /**
     * Returns the tag that {@code element} is, or null if it is not a tag. {@code onAnOccurrence}
     * is true if the parent of {@code element} is an occurrence with an eId.
     */
    private static @Nullable Tag tag(Element element, boolean onAnOccurrence) {
      var act = element.attribute("amendingAct");
      var modification = element.attribute("modification");
      if (act == null || modification == null) {
        return null;
      }
      return new Tag(
          act, Modification.of(modification), onAnOccurrence && element.name().equals("tag"));
    }

    /** Returns whether {@code element} holds an occurrence with an eId, at any depth. */
    private static boolean holdsOccurrences(Element element) {
      return element.children().stream()
          .anyMatch(child -> eId(child) != null || holdsOccurrences(child));
    }

    /** Returns the eId of an occurrence. Returns null for any other element. */
    private static @Nullable String eId(Element element) {
      return element.name().equals("occurrence") ? element.attribute("eId") : null;
    }
  }
}
