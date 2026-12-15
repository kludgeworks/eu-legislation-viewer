// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.block;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.footnote;
import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Occurrences.Occurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.Opening;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.ReadOccurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Article 5 keeps its heading and moves its opening words into its first paragraph, which refers to
 * the footnote OPENING. Constructed occurrences: the footnotes of the later heading count too.
 */
class WhatCountsAsADifferenceTest {
  private static final Element HEADING = footnote("ftn_1", "Heading note.");
  private static final Element OPENING = footnote("ftn_2", "Opening note.");

  @Test
  void aFootnoteThatTheLaterHeadingAddsIsADifference() {
    assertThat(moved(List.of(OPENING), List.of(HEADING))).hasValue(Kind.CHANGED);
  }

  @Test
  void theSameFootnotesOnTheHeadingAndTheFirstParagraphAreNoDifference() {
    assertThat(moved(List.of(HEADING, OPENING), List.of(HEADING))).isEmpty();
  }

  @Test
  void aFootnoteWithTheSameWordsAndAnotherNumberIsNoDifference() {
    assertThat(moved(List.of(footnote("ftn_3", "Opening note.")), List.of())).isEmpty();
  }

  private static Optional<Kind> moved(List<Element> earlier, List<Element> later) {
    var opening =
        new Opening(
            read(occurrence("art_5", earlier), List.of("Heading", "Opening.")),
            read(occurrence("art_5", later), List.of("Heading")),
            read(occurrence("art_5/unp_1", List.of(OPENING)), List.of("Opening.")),
            false,
            List.of());
    return WhatCountsAsADifference.oneDifferenceForEachOccurrence(true, true, true, null, opening);
  }

  private static ReadOccurrence read(Occurrence occurrence, List<String> words) {
    return new ReadOccurrence(occurrence, words, occurrence.footnoteKeys());
  }

  /** An article, whose own blocks refer to {@code footnotes}. */
  private static Occurrence occurrence(String eId, List<Element> footnotes) {
    var element = BuiltTexts.occurrence(eId);
    return new Occurrence(
        eId, null, null, element, List.of(block("p", eId)), footnotes, List.of(), null);
  }
}
