// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonRuleBook;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Standing;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceBuilder;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Edits.Edited;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Occurrences.Occurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.Insertion;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.Opening;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.ReadOccurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.WordsOfBlock;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Compares the occurrences of two texts.
 *
 * @param rules the rules about what a difference is
 * @param edits the editor of texts
 * @param tags the rules of the tags of an occurrence
 * @param before the occurrences of the earlier text
 * @param after the occurrences of the later text
 * @param pairs which occurrence of the later text is which occurrence of the earlier text
 */
record Comparer(
    EditsOfAnOccurrence rules,
    Edits edits,
    TagsOfAnOccurrence tags,
    Occurrences before,
    Occurrences after,
    Pairing pairs) {

  /** Makes a comparer with the services of the rule book of the comparison. */
  Comparer(Occurrences before, Occurrences after, Pairing pairs) {
    this(
        ComparisonRuleBook.seam(EditsOfAnOccurrence.class),
        ComparisonRuleBook.seam(Edits.class),
        before,
        after,
        pairs);
  }

  /**
   * Makes a comparer with {@code rules} and {@code edits}, and the tags of the rule book of the
   * comparison.
   */
  Comparer(
      EditsOfAnOccurrence rules,
      Edits edits,
      Occurrences before,
      Occurrences after,
      Pairing pairs) {
    this(rules, edits, ComparisonRuleBook.seam(TagsOfAnOccurrence.class), before, after, pairs);
  }

  /**
   * Returns the occurrences in the occurrence {@code is} of the later text, compared with the
   * occurrences in the occurrence {@code was} that it pairs with. If both are null, returns the
   * outermost occurrences.
   *
   * <p>The rule one-difference-for-each-occurrence tells what each occurrence is. The occurrences
   * are in the order of the later text, and each deleted occurrence is where the rule
   * deleted-text-is-where-it-was puts it. An occurrence that moved out of {@code was} is not
   * deleted: it shows where the later text has it.
   */
  List<ComparedOccurrence> occurrences(@Nullable Occurrence was, @Nullable Occurrence is) {
    var earlier = in(before, was);
    var later = in(after, is);
    var laterOf = new ArrayList<Integer>();
    for (var occurrence : earlier) {
      var now = pairs.is(occurrence);
      laterOf.add(now == null ? -1 : later.indexOf(now));
    }
    // The deleted occurrences that stand before each later occurrence, then those that stand last.
    var deleted = new ArrayList<List<ComparedOccurrence>>();
    for (var j = 0; j <= later.size(); j++) {
      deleted.add(new ArrayList<>());
    }
    for (var i = 0; i < earlier.size(); i++) {
      var occurrence = earlier.get(i);
      var kind = rules.kind(true, pairs.is(occurrence) != null, false, null, null);
      if (kind.equals(Optional.of(Kind.DELETED))) {
        var place = rules.deletedTextStands(laterOf, i);
        deleted.get(place).add(deleted(occurrence, is, standing(later, place, is)));
      }
    }
    var nodes = new ArrayList<ComparedOccurrence>(deleted.getFirst());
    for (var j = 0; j < later.size(); j++) {
      var occurrence = later.get(j);
      nodes.add(compared(pairs.was(occurrence), occurrence, was, is));
      nodes.addAll(deleted.get(j + 1));
    }
    return nodes;
  }

  /** Returns the occurrence {@code is} of the later text, compared with what it was, if any. */
  private ComparedOccurrence compared(
      @Nullable Occurrence was,
      Occurrence is,
      @Nullable Occurrence earlierHolder,
      @Nullable Occurrence laterHolder) {
    if (was == null) {
      return inserted(is, earlierHolder, laterHolder);
    }
    var editing = OccurrenceEdits.of(was, is);
    var kind = rules.kind(true, true, editing != null, null, firstParagraph(was, is).orElse(null));
    return editing != null && kind.equals(Optional.of(Kind.CHANGED))
        ? changed(was, is, editing)
        : ComparedOccurrence.of(is, false, null, null, occurrences(was, is));
  }

  /**
   * Returns the occurrence {@code occurrence} of only the earlier text. It was in the later
   * occurrence {@code in}, and it {@code stands} there.
   */
  private ComparedOccurrence deleted(
      Occurrence occurrence, @Nullable Occurrence in, @Nullable Standing stands) {
    var difference =
        whole(
            occurrence,
            before,
            Kind.DELETED,
            new Difference.Where(
                in == null ? null : in.eId(),
                occurrence.list(),
                deletedSection(occurrence, in),
                stands),
            new Difference.Tags(tags.deleted(occurrence, after, in), tags.of(occurrence, before)));
    return ComparedOccurrence.of(occurrence, true, difference, null, List.of());
  }

  /**
   * Returns the section of the deleted occurrence {@code occurrence}, which was in the later
   * occurrence {@code in}. A deleted occurrence with a rank is its own section in the earlier text.
   * If the later text keeps it as a kept deletion, the outline of the later text does not list it,
   * so its section is the section of {@code in}: where it stood in the later text. For example, the
   * comparison of 2015/1998 of 31 December 2021 and of 1 January 2026 counts Attachment 6-D,
   * deleted by 2022/1174, under the annex. Any other deleted occurrence keeps its section in the
   * earlier text.
   */
  private @Nullable String deletedSection(Occurrence occurrence, @Nullable Occurrence in) {
    if (occurrence.element().attribute("rank") == null
        || !after.tags().deletedOccurrences().containsKey(occurrence.eId())) {
      return occurrence.section();
    }
    return in == null ? null : in.section();
  }

  /**
   * Returns how a difference cites the place of a deleted occurrence that stands at {@code place}
   * among {@code later}, the occurrences of the later occurrence {@code in}: after the occurrence
   * before that place. If it comes first, before the first occurrence. If {@code in} has none,
   * after {@code in}. Null if it comes first among the outermost occurrences and the later text has
   * none: at the end of the text.
   */
  private static @Nullable Standing standing(
      List<Occurrence> later, int place, @Nullable Occurrence in) {
    if (place > 0) {
      return new Standing(later.get(place - 1).eId(), true);
    }
    if (!later.isEmpty()) {
      return new Standing(later.getFirst().eId(), false);
    }
    return in == null ? null : new Standing(in.eId(), true);
  }

  /** Returns the occurrence {@code occurrence} of only the later text. */
  private ComparedOccurrence inserted(
      Occurrence occurrence, @Nullable Occurrence earlierHolder, @Nullable Occurrence laterHolder) {
    var in = after.around(occurrence.eId(), occurrence.parent());
    var insertion =
        new Insertion(
            words(occurrence),
            in == null ? List.of() : words(in),
            !occurrence.footnotes().isEmpty(),
            childrenPair(occurrence));
    var opening =
        firstParagraph(earlierHolder, laterHolder)
            .filter(facts -> facts.first().occurrence().equals(occurrence));
    if (rules.kind(false, true, false, insertion, opening.orElse(null)).isEmpty()) {
      return ComparedOccurrence.of(occurrence, false, null, null, occurrences(null, occurrence));
    }
    var difference =
        whole(
            occurrence,
            after,
            Kind.INSERTED,
            new Difference.Where(
                occurrence.parent(), occurrence.list(), occurrence.section(), null),
            new Difference.Tags(tags.of(occurrence, after), List.of()));
    return ComparedOccurrence.of(occurrence, false, difference, null, List.of());
  }

  /** Reads the first paragraph and its enclosing provision in both texts. */
  private Optional<Opening> firstParagraph(@Nullable Occurrence was, @Nullable Occurrence is) {
    if (was == null || is == null || is.occurrences().isEmpty()) {
      return Optional.empty();
    }
    return Optional.ofNullable(after.get(is.occurrences().getFirst()))
        .map(first ->
            new Opening(
                new ReadOccurrence(was, was.keys(), was.footnoteKeys()),
                new ReadOccurrence(is, is.keys(), is.footnoteKeys()),
                new ReadOccurrence(first, first.keys(), first.footnoteKeys()),
                pairs.was(first) != null,
                childrenPair(first)));
  }

  private List<Boolean> childrenPair(Occurrence occurrence) {
    return in(after, occurrence).stream().map(child -> pairs.was(child) != null).toList();
  }

  private static List<WordsOfBlock> words(Occurrence occurrence) {
    return occurrence.blocks().stream()
        .map(block -> new WordsOfBlock(block.name(), Wording.key(block)))
        .toList();
  }

  /**
   * Returns the changed occurrence {@code is} of the later text, with its edits against the
   * occurrence {@code was} of the earlier text that it pairs with.
   */
  private ComparedOccurrence changed(Occurrence was, Occurrence is, OccurrenceEdits editing) {
    var occurrences = occurrences(was, is);
    var difference =
        DifferenceBuilder.builder()
            .eId(is.eId())
            .kind(Kind.CHANGED)
            .occurrence(sibling(is))
            .inserted(editing.blocks().inserted())
            .deleted(editing.blocks().deleted())
            .where(new Difference.Where(is.parent(), is.list(), is.section(), null))
            .tags(
                new Difference.Tags(
                    tags.of(is, after, !editing.tables().isEmpty()),
                    tags.of(was, before, !editing.tables().isEmpty())))
            .tables(editing.tables());
    var node = ComparedOccurrence.of(is, false, difference, editing, occurrences);
    difference.shown(ShownOccurrence.of(node, false));
    return node;
  }

  /**
   * Returns {@code occurrence} of {@code occurrences} as a whole difference, with every word in it
   * shown inserted or deleted, by its {@code kind}. The occurrence is {@code where} in the later
   * text, and has the {@code tagged}.
   */
  private DifferenceBuilder whole(
      Occurrence occurrence,
      Occurrences occurrences,
      Kind kind,
      Difference.Where where,
      Difference.Tags tagged) {
    var inserted = kind == Kind.INSERTED;
    var edited = edits(occurrence.element(), inserted);
    var shown = edited.element();
    var insertedWords = edited.inserted();
    var deletedWords = edited.deleted();
    var referred = occurrences.footnotesOf(occurrence.element());
    if (!referred.isEmpty()) {
      var footnotes = edits(Differ.footnotes(referred), inserted);
      var children = new ArrayList<>(shown.children());
      children.add(footnotes.element());
      shown = Differ.copy(shown, children);
      insertedWords += footnotes.inserted();
      deletedWords += footnotes.deleted();
    }
    return DifferenceBuilder.builder()
        .eId(occurrence.eId())
        .kind(kind)
        .occurrence(sibling(occurrence))
        .shown(shown)
        .inserted(insertedWords)
        .deleted(deletedWords)
        .where(where)
        .tags(tagged)
        .tables(List.of());
  }

  /** Returns {@code element} with every word in it shown inserted, or shown deleted. */
  private Edited edits(Element element, boolean inserted) {
    return inserted ? edits.shown(null, element) : edits.shown(element, null);
  }

  /**
   * Returns the occurrences directly in {@code occurrence} of {@code occurrences}, or its outermost
   * occurrences.
   */
  private static List<Occurrence> in(Occurrences occurrences, @Nullable Occurrence occurrence) {
    var found = new ArrayList<Occurrence>();
    for (var eId : occurrences.in(occurrence == null ? null : occurrence.eId())) {
      var each = occurrences.get(eId);
      if (each != null) {
        found.add(each);
      }
    }
    return found;
  }

  /** Returns {@code occurrence} as a difference or a fold cites it: its eId, kind and num. */
  static Sibling sibling(Occurrence occurrence) {
    var num =
        occurrence.blocks().stream()
            .filter(block -> block.name().equals("num"))
            .findFirst()
            .map(Wording::of)
            .orElse("");
    var kind = occurrence.element().attribute("kind");
    return new Sibling(occurrence.eId(), kind == null ? "" : kind, num);
  }
}
