// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import dev.groknull.kludgeworks.eu.legislation.rules.BusinessRule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.SequencedSet;
import java.util.Set;
import java.util.function.Predicate;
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
 *     are the tags on the occurrence and on its parts that have no eId: its blocks, its tables and
 *     their rows, its paragraphs without a number, its words, and its kept deletions of words. Each
 *     tag tells the part that it is on ({@link Tag.On}). The tags of an occurrence in it are not
 *     its own tags. A kept deletion that holds an occurrence is not a part of it. An occurrence
 *     without tags is left out.
 * @param deletedOccurrences the tags of the kept deletions that hold occurrences, by the eId of
 *     each outermost occurrence in them. These are the tags of the act that deleted the occurrence.
 *     For example, the text of 2015/1998 of 22 March 2026 keeps point 6.1.3 of its annex, deleted
 *     by 2019/103, before the point 6.1.3 that 2022/1174 inserted.
 * @param title the tags in the title of the act
 * @param elsewhere the other tags of the text: the tags in a part that is not an occurrence and not
 *     the title, for example a deleted footnote or the conclusions, and the tags in an occurrence
 *     that a kept deletion holds
 * @param fromAround the tags on the nearest occurrence around each occurrence that an act put in
 *     its form whole ({@link Tag.On#WHOLE}), with that occurrence, by the eId of the occurrence in
 *     it. An occurrence that no such occurrence holds, and an occurrence that a kept deletion
 *     holds, are left out. Where two occurrences have the same eId, the first counts. For example,
 *     the text of 2015/1998 of 22 March 2026 has point 1.2.2.3 point (a) in point 1.2.2.3, which
 *     2026/449 replaced.
 */
@ValueObject
public record Tagging(
    Map<String, List<Tag>> occurrences,
    Map<String, List<Tag>> deletedOccurrences,
    List<Tag> title,
    List<Tag> elsewhere,
    Map<String, TagsOf> fromAround) {

  public Tagging {
    occurrences = copy(occurrences);
    deletedOccurrences = copy(deletedOccurrences);
    title = List.copyOf(title);
    elsewhere = List.copyOf(elsewhere);
    fromAround = Map.copyOf(fromAround);
  }

  /**
   * The tags of an occurrence, and the occurrence that they are on.
   *
   * @param tags the tags, each once and in the order of the text. Empty if the occurrence has none.
   * @param takenFrom the eId of the occurrence around it that the tags are on. Null for the own
   *     tags of the occurrence, and for no tags.
   */
  @ValueObject
  public record TagsOf(List<Tag> tags, @Nullable String takenFrom) {
    public TagsOf {
      tags = List.copyOf(tags);
    }
  }

  /** Returns the tagging of a text that has no tags. */
  public static Tagging none() {
    return new Tagging(Map.of(), Map.of(), List.of(), List.of(), Map.of());
  }

  /**
   * Returns the tags of the occurrence {@code eId}: its own tags ({@link #occurrences}), each once
   * and in order. An occurrence without tags of its own takes the tags on the nearest occurrence
   * around it that an act put in its form whole ({@link Tag.On#WHOLE}): the act replaced or
   * inserted that occurrence with all that is in it. For example, the text of 2015/1998 of 22 March
   * 2026 tags point 1.2.2.3 with 2026/449, which replaced it. Point 1.2.2.3 point (a) has no tags
   * of its own, so it has the tag of 2026/449, taken from point 1.2.2.3.
   */
  public TagsOf tagsOf(String eId) {
    return tagsOf(eId, tag -> true);
  }

  /**
   * Returns the tags of the occurrence {@code eId}, as {@link #tagsOf(String)} does, with only the
   * own tags that {@code own} accepts as its own. For example, a comparison that compares the
   * tables of an occurrence by their rows takes the tags in the tables as tags of the rows, not of
   * the occurrence.
   */
  @BusinessRule(group = RuleGroup.WHO_MADE_A_CHANGE, name = "tags-of-an-occurrence", revision = 5)
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "the-history-of-a-provision",
      revision = 3)
  public TagsOf tagsOf(String eId, Predicate<Tag> own) {
    var itsOwn = occurrences.getOrDefault(eId, List.of()).stream().filter(own).toList();
    return itsOwn.isEmpty()
        ? fromAround.getOrDefault(eId, new TagsOf(List.of(), null))
        : new TagsOf(itsOwn, null);
  }

  /**
   * Returns the tags of {@code text}, by the part of the text that each tag is on.
   *
   * @param text the element of a text, {@code legalText}
   */
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "the-history-of-a-provision",
      revision = 3)
  @BusinessRule(group = RuleGroup.WHO_MADE_A_CHANGE, name = "tags-of-an-occurrence", revision = 5)
  public static Tagging of(Element text) {
    var reading = new Reading();
    reading.read(text, null, null, false, false);
    return new Tagging(
        lists(reading.occurrences),
        reading.deletedOccurrences,
        List.copyOf(reading.title),
        List.copyOf(reading.elsewhere),
        reading.fromAround);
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
    final Map<String, TagsOf> fromAround = new LinkedHashMap<>();
    final Set<String> read = new HashSet<>();

    /**
     * Reads the children of {@code element}. {@code occurrence} is the eId of the nearest
     * occurrence around them, or null for none. {@code whole} are the tags on the nearest
     * occurrence around them that an act put in its form whole, or null for none. {@code inTitle}
     * is true in the title of the act. {@code inTable} is true in a table of that occurrence
     * ({@link Tag.On#TABLE}).
     */
    void read(
        Element element,
        @Nullable String occurrence,
        @Nullable TagsOf whole,
        boolean inTitle,
        boolean inTable) {
      var isOccurrence = occurrence != null && occurrence.equals(eId(element));
      for (var child : element.children()) {
        if (child.name().equals("deleted") && holdsOccurrences(child)) {
          keptDeletion(child);
          continue;
        }
        var ofTheTable = inTable || ofATable(element, child);
        var tag = tag(child, isOccurrence, ofTheTable);
        if (tag != null) {
          (occurrence != null
                  ? occurrences.computeIfAbsent(occurrence, each -> new LinkedHashSet<>())
                  : inTitle ? title : elsewhere)
              .add(tag);
        }
        var eId = eId(child);
        var wholeAround = whole;
        if (eId != null) {
          if (read.add(eId) && whole != null) {
            fromAround.put(eId, whole);
          }
          var itsWhole = whole(child);
          if (!itsWhole.isEmpty()) {
            wholeAround = new TagsOf(itsWhole, eId);
          }
        }
        read(
            child,
            eId != null ? eId : occurrence,
            wholeAround,
            inTitle || child.name().equals("preface"),
            eId == null && ofTheTable);
      }
    }

    /**
     * Returns the tags by which an act replaced or inserted the occurrence {@code occurrence}
     * whole, in order. The occurrences in it take these tags. A tag by which an act renumbered or
     * deleted the occurrence is not one of them: the act did not put the occurrences in it in their
     * form.
     */
    private static List<Tag> whole(Element occurrence) {
      var tags = new LinkedHashSet<Tag>();
      for (var child : occurrence.children()) {
        var tag = child.name().equals("tag") ? tag(child, true, false) : null;
        if (tag != null
            && (tag.modification() == Modification.REPLACED
                || tag.modification() == Modification.INSERTED)) {
          tags.add(tag);
        }
      }
      return List.copyOf(tags);
    }

    /**
     * Reads a kept deletion that holds occurrences. Its tags go to each outermost occurrence in it.
     * The tags in such an occurrence are elsewhere.
     */
    private void keptDeletion(Element deletion) {
      SequencedSet<Tag> tags = new LinkedHashSet<>();
      var own = tag(deletion, false, false);
      if (own != null) {
        tags.add(own);
      }
      for (var child : deletion.children()) {
        var tag = child.name().equals("tag") ? tag(child, true, false) : null;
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
      var tag = tag(element, false, false);
      if (tag != null) {
        elsewhere.add(tag);
      }
      element.children().forEach(child -> deleted(child, tags));
    }

    /** Puts each tag in {@code element}, at any depth, elsewhere. */
    private void inside(Element element) {
      var isOccurrence = eId(element) != null;
      for (var child : element.children()) {
        var tag = tag(child, isOccurrence, false);
        if (tag != null) {
          elsewhere.add(tag);
        }
        inside(child);
      }
    }

    /**
     * Returns the tag that {@code element} is, or null if it is not a tag. {@code onAnOccurrence}
     * is true if the parent of {@code element} is an occurrence with an eId. {@code inATable} is
     * true if {@code element} is in a table of the occurrence.
     */
    private static @Nullable Tag tag(Element element, boolean onAnOccurrence, boolean inATable) {
      var act = element.attribute("amendingAct");
      var modification = element.attribute("modification");
      if (act == null || modification == null) {
        return null;
      }
      var on =
          onAnOccurrence && element.name().equals("tag")
              ? Tag.On.WHOLE
              : inATable ? Tag.On.TABLE : Tag.On.PART;
      return new Tag(act, Modification.of(modification), on);
    }

    /**
     * Returns whether {@code child} of {@code element} is a part of a table: a {@code tag}, a group
     * of rows or a row of the table. A caption is not.
     */
    private static boolean ofATable(Element element, Element child) {
      return element.name().equals("table")
          && Set.of("tag", "rowGroup", "tr").contains(child.name());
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
