// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content.model;

import static dev.kludgeworks.eulaw.content.AttributeNames.AMENDING_ACT;
import static dev.kludgeworks.eulaw.content.AttributeNames.E_ID;
import static dev.kludgeworks.eulaw.content.AttributeNames.MODIFICATION;
import static dev.kludgeworks.eulaw.content.ElementNames.DELETED;
import static dev.kludgeworks.eulaw.content.ElementNames.OCCURRENCE;
import static dev.kludgeworks.eulaw.content.ElementNames.PREFACE;
import static dev.kludgeworks.eulaw.content.ElementNames.ROW_GROUP;
import static dev.kludgeworks.eulaw.content.ElementNames.TABLE;
import static dev.kludgeworks.eulaw.content.ElementNames.TAG;
import static dev.kludgeworks.eulaw.content.ElementNames.TR;

import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.Modification;
import dev.kludgeworks.eulaw.content.Tag;
import dev.kludgeworks.eulaw.content.Tagging;
import dev.kludgeworks.eulaw.content.Tagging.TagsOf;
import dev.kludgeworks.eulaw.rules.Rule;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.SequencedSet;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * A tag on a table and on a different part counts one time, as the tag on that part. An act that
 * put an occurrence in its form whole has a tag on the whole occurrence ({@link Tag.On#WHOLE}).
 *
 * {@snippet
 *  lang="properties" file="content/the-tags-of-a-text.feature" region="tags-of-an-occurrence"}
 *
 * @param text the element of a text, {@code legalText}
 */
record TagsOfAnOccurrenceRule(Element text) implements Rule<Tagging> {
  private static final TagsOf NONE = new TagsOf(List.of(), null);

  @Override
  public Tagging answer() {
    var reading = new Reading();
    reading.read(text, null, null, false, false);
    var tags = new LinkedHashMap<String, TagsOf>();
    var outsideTables = new LinkedHashMap<String, TagsOf>();
    var eIds = new LinkedHashSet<>(reading.occurrences.keySet());
    eIds.addAll(reading.fromAround.keySet());
    for (var eId : eIds) {
      var own = List.copyOf(reading.occurrences.getOrDefault(eId, new LinkedHashSet<>()));
      var around = reading.fromAround.getOrDefault(eId, NONE);
      var all = ownElseAround(own, around);
      if (!all.tags().isEmpty()) {
        tags.put(eId, all);
      }
      var outside =
          ownElseAround(own.stream().filter(tag -> tag.on() != Tag.On.TABLE).toList(), around);
      if (!outside.tags().isEmpty()) {
        outsideTables.put(eId, outside);
      }
    }
    return new Tagging(
        lists(reading.occurrences),
        reading.deletedOccurrences,
        List.copyOf(reading.title),
        List.copyOf(reading.elsewhere),
        tags,
        outsideTables);
  }

  /**
   * Returns {@code own}, each act and modification one time, in order, else {@code around}. Of the
   * tags of one act and modification, the one on the whole occurrence counts, else the one on a
   * part that is not a table.
   */
  private static TagsOf ownElseAround(List<Tag> own, TagsOf around) {
    if (own.isEmpty()) {
      return around;
    }
    var once = new LinkedHashMap<Map.Entry<String, Modification>, Tag>();
    for (var tag : own) {
      once.merge(
          Map.entry(tag.act(), tag.modification()),
          tag,
          (first, other) -> rank(other) < rank(first) ? other : first);
    }
    return new TagsOf(List.copyOf(once.values()), null);
  }

  /**
   * Returns the rank of the part that {@code tag} is on: the whole occurrence first, a table last.
   */
  private static int rank(Tag tag) {
    return switch (tag.on()) {
      case WHOLE -> 0;
      case PART -> 1;
      case TABLE -> 2;
    };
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
     * occurrence whose element holds them, or null for none. {@code whole} are the tags on the
     * nearest occurrence whose element holds them that an act put in its form whole, or null for
     * none. {@code inTitle} is true in the title of the act. {@code inTable} is true in a table of
     * that occurrence ({@link Tag.On#TABLE}).
     */
    void read(
        Element element,
        @Nullable String occurrence,
        @Nullable TagsOf whole,
        boolean inTitle,
        boolean inTable) {
      var isOccurrence = occurrence != null && occurrence.equals(eId(element));
      for (var child : element.children()) {
        if (DELETED.equals(child.name()) && holdsOccurrences(child)) {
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
          if (read.add(eId) && wholeAround != null) {
            fromAround.put(eId, wholeAround);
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
            inTitle || PREFACE.equals(child.name()),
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
        var tag = TAG.equals(child.name()) ? tag(child, true, false) : null;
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
        var tag = TAG.equals(child.name()) ? tag(child, true, false) : null;
        if (tag != null) {
          tags.add(tag);
        }
      }
      var deleting = List.copyOf(tags);
      for (var child : deletion.children()) {
        if (!TAG.equals(child.name())) {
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
      var act = element.attribute(AMENDING_ACT);
      var modification = element.attribute(MODIFICATION);
      if (act == null || modification == null) {
        return null;
      }
      var on =
          onAnOccurrence && TAG.equals(element.name())
              ? Tag.On.WHOLE
              : inATable ? Tag.On.TABLE : Tag.On.PART;
      return new Tag(act, Modification.of(modification), on);
    }

    /**
     * Returns whether {@code child} of {@code element} is a part of a table: a {@code tag}, a group
     * of rows or a row of the table. A caption is not.
     */
    private static boolean ofATable(Element element, Element child) {
      return TABLE.equals(element.name()) && Set.of(TAG, ROW_GROUP, TR).contains(child.name());
    }

    /** Returns whether {@code element} holds an occurrence with an eId, at any depth. */
    private static boolean holdsOccurrences(Element element) {
      return element.children().stream()
          .anyMatch(child -> eId(child) != null || holdsOccurrences(child));
    }

    /** Returns the eId of an occurrence. Returns null for any other element. */
    private static @Nullable String eId(Element element) {
      return OCCURRENCE.equals(element.name()) ? element.attribute(E_ID) : null;
    }
  }
}
