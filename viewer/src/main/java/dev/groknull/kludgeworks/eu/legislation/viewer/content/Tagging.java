// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import dev.groknull.kludgeworks.eu.legislation.rules.BusinessRule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.SequencedSet;
import java.util.Set;
import java.util.stream.Collectors;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The tags of a text, by the part of the text that each tag is on. Each tag of the text is in one
 * of the four parts. In each part, each tag is there one time, in the order of the text.
 *
 * @param occurrences the own tags of each occurrence of the text that has an eId, by its eId: the
 *     tags on the occurrence and on its parts that have no eId. Each tag tells the part that it is
 *     on ({@link Tag.On}). The tags of an occurrence in it are not its own tags. A kept deletion
 *     that holds an occurrence is not a part of it. An occurrence without tags is left out.
 * @param deletedOccurrences the tags of the kept deletions that hold occurrences, by the eId of
 *     each outermost occurrence in them. These are the tags of the act that deleted the occurrence.
 *     For example, the text of 2015/1998 of 22 March 2026 keeps point 6.1.3 of its annex, deleted
 *     by 2019/103.
 * @param title the tags in the title of the act
 * @param elsewhere the other tags of the text: the tags in a part that is not an occurrence and not
 *     the title, for example a deleted footnote or the conclusions, and the tags in an occurrence
 *     that a kept deletion holds
 * @param tags the tags of each occurrence, by its eId ({@link #tagsOf(String)}): its own tags, each
 *     act and modification one time, else the tags from around it. An occurrence without tags is
 *     left out.
 * @param outsideTables the tags of each occurrence with the tags in its tables not counted, by its
 *     eId ({@link #tagsOutsideTables}). An occurrence without such tags is left out.
 */
@ValueObject
public record Tagging(
    Map<String, List<Tag>> occurrences,
    Map<String, List<Tag>> deletedOccurrences,
    List<Tag> title,
    List<Tag> elsewhere,
    Map<String, TagsOf> tags,
    Map<String, TagsOf> outsideTables) {

  public Tagging {
    occurrences = copy(occurrences);
    deletedOccurrences = copy(deletedOccurrences);
    title = List.copyOf(title);
    elsewhere = List.copyOf(elsewhere);
    tags = Map.copyOf(tags);
    outsideTables = Map.copyOf(outsideTables);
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

  private static final TagsOf NONE = new TagsOf(List.of(), null);

  /** Returns the tagging of a text that has no tags. */
  public static Tagging none() {
    return new Tagging(Map.of(), Map.of(), List.of(), List.of(), Map.of(), Map.of());
  }

  /**
   * Returns the tags of the occurrence {@code eId}, as {@link #of} gave them: its own tags, each
   * act and modification one time, in order, else the tags from around it. Empty if it has none.
   */
  public TagsOf tagsOf(String eId) {
    return tags.getOrDefault(eId, NONE);
  }

  /**
   * Returns the tags of the occurrence {@code eId} with the tags in its tables not counted, as
   * {@link #of} gave them. For example, a comparison that compares the tables of an occurrence by
   * their rows takes the tags in the tables as tags of the rows, not of the occurrence.
   */
  public TagsOf tagsOutsideTables(String eId) {
    return outsideTables.getOrDefault(eId, NONE);
  }

  /**
   * Returns the tags of {@code text}, by the part of the text that each tag is on, and the tags of
   * each occurrence. The own tags of an occurrence are the tags on it and on its parts that have no
   * number: its words, its paragraphs without a number, its tables, and the words that an act
   * deleted in it. A deleted provision that the text keeps is not a part of the occurrence around
   * it: its tags are the tags of the act that deleted it ({@link #deletedOccurrences}).
   *
   * <p>The tags of an occurrence are its own tags, each act and modification one time, in order. A
   * tag on a table and on a different part counts one time, as the tag on that part. An occurrence
   * without own tags gets the tags on the nearest occurrence around it that an act put in its form
   * whole ({@link Tag.On#WHOLE}): the act replaced or inserted that occurrence with all that is in
   * it. The occurrence around a level of an annex is the level that holds it, also where legal-text
   * keeps the two beside each other ({@link OccurrenceAround}). For example, the text of 2015/1998
   * of 22 March 2026 tags point 1.2.2.3 with 2026/449, which replaced it. Its point (a) has no own
   * tags, so it takes that tag from point 1.2.2.3. The tags outside the tables of an occurrence are
   * found in the same way, without the tags in its tables. For example, the text of 692/2008 of 4
   * February 2015 tags only the table of Annex III, point 3.8, indent 5, so outside its table the
   * indent takes the tag of 630/2012 from point 3.8.
   *
   * @param text the element of a text, {@code legalText}
   */
  @BusinessRule(group = RuleGroup.THE_TAGS_OF_A_TEXT, name = "tags-of-an-occurrence", revision = 7)
  public static Tagging of(Element text) {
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
     * The tags on the nearest occurrence that an act put in its form whole, for the occurrences in
     * each occurrence, by its eId. The occurrence itself counts. An occurrence without such tags is
     * left out.
     */
    final Map<String, TagsOf> wholeIn = new HashMap<>();

    /**
     * Reads the children of {@code element}. {@code occurrence} is the eId of the nearest
     * occurrence whose element holds them, or null for none. {@code whole} are the tags on the
     * nearest occurrence around them that an act put in its form whole, or null for none. A level
     * of an annex that legal-text keeps flat takes them from the occurrence around it ({@link
     * OccurrenceAround}), not from {@code whole}. {@code inTitle} is true in the title of the act.
     * {@code inTable} is true in a table of that occurrence ({@link Tag.On#TABLE}).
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
          var around = OccurrenceAround.of(eId, occurrence, read::contains);
          if (around != null && !around.equals(occurrence)) {
            wholeAround = wholeIn.get(around);
          }
          if (read.add(eId) && wholeAround != null) {
            fromAround.put(eId, wholeAround);
          }
          var itsWhole = whole(child);
          if (!itsWhole.isEmpty()) {
            wholeAround = new TagsOf(itsWhole, eId);
          }
          if (wholeAround != null) {
            wholeIn.putIfAbsent(eId, wholeAround);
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
