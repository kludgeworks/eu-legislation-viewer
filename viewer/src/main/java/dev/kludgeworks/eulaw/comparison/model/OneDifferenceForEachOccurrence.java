// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.content.ElementName.HEADING;
import static dev.kludgeworks.eulaw.content.ElementName.NUM;

import dev.kludgeworks.eulaw.comparison.Difference.Kind;
import dev.kludgeworks.eulaw.comparison.model.WhatCountsAsADifference.Insertion;
import dev.kludgeworks.eulaw.comparison.model.WhatCountsAsADifference.Opening;
import dev.kludgeworks.eulaw.comparison.model.WhatCountsAsADifference.ReadOccurrence;
import dev.kludgeworks.eulaw.content.AttributeValues.OccurrenceKind;
import dev.kludgeworks.eulaw.content.EIdName;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.rules.Rule;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * If no case applies, the occurrence is no difference.
 *
 * {@snippet
 *  lang="properties" file="comparison/what-counts-as-a-difference.feature" region="one-difference-for-each-occurrence"
 * }
 *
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
    if (!inTheLaterText) {
      return Optional.of(Kind.DELETED);
    }
    if (!inTheEarlierText && addsWords(Objects.requireNonNull(insertion))) {
      return Optional.of(Kind.INSERTED);
    }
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
                    (block.kind() == HEADING || block.kind() == NUM)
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
    var suffix =
        later.element().attribute(OccurrenceKind.KIND_KEY) == OccurrenceKind.ARTICLE
            ? "/" + EIdName.UNNUMBERED.numbered("1")
            : "/" + EIdName.SUBPARAGRAPH.numbered("1");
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
