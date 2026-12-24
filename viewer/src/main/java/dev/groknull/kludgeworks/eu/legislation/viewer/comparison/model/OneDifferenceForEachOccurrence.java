// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleForm;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.Insertion;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.Opening;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.ReadOccurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.Order;

/**
 * An occurrence is one difference if it is inserted, deleted or has changed words of its own. A
 * move alone is no difference. This includes the unchanged opening of a provision that moves into a
 * first paragraph. The answer is the kind of the difference that the occurrence is. If no case
 * applies, the occurrence is no difference.
 */
@Kludgement(
    group = RuleGroup.WHAT_COUNTS_AS_A_DIFFERENCE,
    name = "one-difference-for-each-occurrence",
    form = RuleForm.FIRST_OR_NONE)
interface OneDifferenceForEachOccurrence extends Rule<OneDifferenceForEachOccurrence.Facts, Kind> {

  /**
   * What the rule reads of an occurrence.
   *
   * @param inTheEarlierText whether the earlier text has the occurrence
   * @param inTheLaterText whether the later text has the occurrence
   * @param ownWordsDiffer whether the own words of the occurrence differ between the two texts
   * @param insertion the words and pairs of the children of an occurrence of only the later text
   * @param opening the first paragraph of a provision of both texts, if any
   */
  @ValueObject
  record Facts(
      boolean inTheEarlierText,
      boolean inTheLaterText,
      boolean ownWordsDiffer,
      @Nullable Insertion insertion,
      @Nullable Opening opening) {}

  /** An occurrence of only the earlier text is deleted. */
  @Order(10)
  final class OccurrenceOfOnlyTheEarlierText implements OneDifferenceForEachOccurrence {
    @Override
    public boolean supports(Facts facts) {
      return !facts.inTheLaterText();
    }

    @Override
    public Kind answer(Facts facts) {
      return Kind.DELETED;
    }
  }

  /**
   * An occurrence of only the later text is inserted, unless each occurrence in it pairs and it
   * adds no words of its own: it only repeats the heading or the number of the level around it, or
   * it is the opening that moves into a first paragraph.
   */
  @Order(20)
  final class OccurrenceOfOnlyTheLaterText implements OneDifferenceForEachOccurrence {
    @Override
    public boolean supports(Facts facts) {
      if (facts.inTheEarlierText() || !facts.inTheLaterText()) {
        return false;
      }
      var insertion = Objects.requireNonNull(facts.insertion());
      var onlyRepeatedLabels =
          !insertion.hasFootnotes()
              && insertion.blocks().stream()
                  .allMatch(block ->
                      ("heading".equals(block.kind()) || "num".equals(block.kind()))
                          && insertion.surroundingBlocks().contains(block));
      var onlyPairedChildren = insertion.childrenPair().stream().allMatch(Boolean::booleanValue);
      return !(onlyPairedChildren && (onlyRepeatedLabels || openingMoved(facts.opening())));
    }

    @Override
    public Kind answer(Facts facts) {
      return Kind.INSERTED;
    }
  }

  /**
   * An occurrence of both texts is changed if its own words differ, and they are not only the
   * opening that moves into its first paragraph.
   */
  @Order(30)
  final class OccurrenceOfBothTexts implements OneDifferenceForEachOccurrence {
    @Override
    public boolean supports(Facts facts) {
      return facts.inTheEarlierText()
          && facts.inTheLaterText()
          && facts.ownWordsDiffer()
          && !openingMoved(facts.opening());
    }

    @Override
    public Kind answer(Facts facts) {
      return Kind.CHANGED;
    }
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
