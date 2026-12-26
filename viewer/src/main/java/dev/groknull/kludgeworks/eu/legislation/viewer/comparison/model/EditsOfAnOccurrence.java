// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import com.github.difflib.patch.AbstractDelta;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison.Side;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.EachOccurrenceOneTime.Placed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.TableRowByRow;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.BlockWithAFigureComparesByItsPieces;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.DeletedTextIsWhereItWas;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.FigureComparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.FootnotesBelongToTheirOccurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.ImageShowsBeforeAndAfter;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.Insertion;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.Opening;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.PreambleOfOneText;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.ReplacedPhrase;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.SameActsOneDifference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.TwoElements;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatTheEditsShow.Shown;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Asks the rules about what kind of difference an occurrence is, and how its edits show. It gives
 * the facts to the rules. It decides nothing about the law.
 */
@Service
final class EditsOfAnOccurrence {

  /**
   * Returns the kind of the difference that an occurrence is: the answer of the first case of
   * {@link OneDifferenceForEachOccurrence} that applies. Empty if the occurrence is no difference.
   *
   * @param inTheEarlierText whether the earlier text has the occurrence
   * @param inTheLaterText whether the later text has the occurrence
   * @param ownWordsDiffer whether the own words of the occurrence differ between the two texts
   * @param insertion the words and pairs of the children of an occurrence of only the later text
   * @param opening the first paragraph of a provision of both texts, if any
   */
  Optional<Kind> kind(
      boolean inTheEarlierText,
      boolean inTheLaterText,
      boolean ownWordsDiffer,
      @Nullable Insertion insertion,
      @Nullable Opening opening) {
    return new OneDifferenceForEachOccurrence(
            inTheEarlierText, inTheLaterText, ownWordsDiffer, insertion, opening)
        .answer();
  }

  /** Returns what the edits of a text show, by which of the two texts have it. */
  Shown shown(boolean inTheEarlierText, boolean inTheLaterText) {
    return new WhatTheEditsShow(inTheEarlierText, inTheLaterText).answer();
  }

  /**
   * Returns how the Differences view places an occurrence of the later text.
   *
   * @param isADifference whether the occurrence itself is a difference
   * @param holdsDifferences whether an occurrence in it is a difference
   */
  Placed placed(boolean isADifference, boolean holdsDifferences) {
    return new EachOccurrenceOneTime(isADifference, holdsDifferences).answer();
  }

  /**
   * Returns whether {@code from} and {@code to} compare by their pieces: as a table row by row, as
   * two figures with the same image, or as a block that holds a figure. Else they compare by their
   * words.
   */
  boolean byPieces(Element from, Element to) {
    var elements = new TwoElements(from, to);
    return new TableRowByRow(elements).answer()
        || new ImageShowsBeforeAndAfter(elements).answer() == FigureComparison.BY_PIECES
        || new BlockWithAFigureComparesByItsPieces(elements).answer();
  }

  /** Returns how {@code was} and {@code is} compare as figures. */
  FigureComparison figure(Element was, Element is) {
    return new ImageShowsBeforeAndAfter(new TwoElements(was, is)).answer();
  }

  /** Returns whether {@code occurrence} shows whole, as one difference with those in it. */
  boolean sameActsOneDifference(ComparedOccurrence occurrence) {
    return new SameActsOneDifference(occurrence).answer();
  }

  /** Returns the text without a preamble, if only the other text has one. */
  Optional<Side> withoutPreamble(boolean earlierHasOne, boolean laterHasOne) {
    return new PreambleOfOneText(earlierHasOne, laterHasOne).answer();
  }

  /** Returns the runs of tokens that differ between {@code before} and {@code after}, in order. */
  List<AbstractDelta<String>> replacedPhrase(List<String> before, List<String> after) {
    return new ReplacedPhrase(before, after).answer();
  }

  /**
   * Returns the position among the later ones that the deleted one at {@code at} stands before.
   * {@code laterOf} gives, for each earlier one, the position of the later one that it pairs with,
   * or -1.
   */
  int deletedTextStands(List<Integer> laterOf, int at) {
    return new DeletedTextIsWhereItWas(laterOf, at).answer();
  }

  /** Returns whether the footnotes that an occurrence refers to differ, by what each says. */
  boolean footnotesDiffer(List<String> was, List<String> is) {
    return new FootnotesBelongToTheirOccurrence(was, is).answer();
  }
}
