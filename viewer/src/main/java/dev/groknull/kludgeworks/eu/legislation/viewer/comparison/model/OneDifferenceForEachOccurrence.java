// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.Insertion;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.Opening;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.ReadOccurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * An occurrence is one difference if it is inserted, deleted or has changed words of its own. A
 * move alone is no difference. This includes the unchanged opening of a provision that moves into a
 * first paragraph. The answer is the kind of the difference that the occurrence is. If no case
 * applies, the occurrence is no difference.
 *
 * @param inTheEarlierText whether the earlier text has the occurrence
 * @param inTheLaterText whether the later text has the occurrence
 * @param ownWordsDiffer whether the own words of the occurrence differ between the two texts
 * @param insertion the words and pairs of the children of an occurrence of only the later text
 * @param opening the first paragraph of a provision of both texts, if any
 */
record OneDifferenceForEachOccurrence(
    boolean inTheEarlierText,
    boolean inTheLaterText,
    boolean ownWordsDiffer,
    @Nullable Insertion insertion,
    @Nullable Opening opening)
    implements Rule<Optional<Kind>> {

  @Override
  public Optional<Kind> answer() {
    // An occurrence of only the earlier text is deleted.
    if (!inTheLaterText) {
      return Optional.of(Kind.DELETED);
    }
    // An occurrence of only the later text is inserted, unless each occurrence in it pairs and it
    // adds no words of its own: it only repeats the heading or the number of the level around it,
    // or it is the opening that moves into a first paragraph.
    if (!inTheEarlierText && addsWords(Objects.requireNonNull(insertion))) {
      return Optional.of(Kind.INSERTED);
    }
    // An occurrence of both texts is changed if its own words differ, and they are not only the
    // opening that moves into its first paragraph.
    if (inTheEarlierText && ownWordsDiffer && !openingMoved(opening)) {
      return Optional.of(Kind.CHANGED);
    }
    return Optional.empty();
  }

  /** Returns whether an occurrence of only the later text adds pairs or words of its own. */
  private boolean addsWords(Insertion inserted) {
    var onlyRepeatedLabels =
        !inserted.hasFootnotes()
            && inserted.blocks().stream()
                .allMatch(block ->
                    ("heading".equals(block.kind()) || "num".equals(block.kind()))
                        && inserted.surroundingBlocks().contains(block));
    var onlyPairedChildren = inserted.childrenPair().stream().allMatch(Boolean::booleanValue);
    return !(onlyPairedChildren && (onlyRepeatedLabels || openingMoved(opening)));
  }

  /** Returns whether the opening of a provision moved, unchanged, into its first paragraph. */
  private static boolean openingMoved(@Nullable Opening opening) {
    if (opening == null) {
      return false;
    }
    var later = opening.later().occurrence();
    var first = opening.first().occurrence();
    var suffix = "article".equals(later.element().attribute("kind")) ? "/unp_1" : "/sub_1";
    if (opening.firstPairs()
        || first.blocks().isEmpty()
        || !first.eId().equals(later.eId() + suffix)) {
      return false;
    }
    var earlier = opening.earlier().occurrence();
    var words = new ArrayList<>(opening.later().words());
    words.addAll(opening.first().words());
    var footnotes = new LinkedHashMap<Element, String>();
    keep(footnotes, opening.later());
    keep(footnotes, opening.first());
    return opening.earlier().words().equals(words)
        && opening.earlier().footnotes().equals(List.copyOf(footnotes.values()))
        && ((earlier.occurrences().isEmpty() && first.occurrences().isEmpty())
            || opening.childrenPair().contains(true));
  }

  /**
   * Adds the footnotes of {@code read} to {@code footnotes}, by footnote, not by words: two
   * footnotes with the same words are two. A footnote that both refer to counts once.
   */
  private static void keep(Map<Element, String> footnotes, ReadOccurrence read) {
    var keys = read.footnotes().iterator();
    for (var footnote : read.occurrence().footnotes()) {
      footnotes.putIfAbsent(footnote, keys.next());
    }
  }
}
