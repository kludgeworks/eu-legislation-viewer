// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.TokenOfAnElement.FormulaIsOnePiece;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.TokenOfAnElement.ImageIsOnePiece;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.TokenOfAnElement.KeptDeletionIsNotWords;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.TokenOfAnElement.Token;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.FormOfApostrophesAndQuotes;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.FullStopAfterANumberIsNoChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.Read;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.SpacesAreNoChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.WhatAWordIs;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.WordsOfAFigure;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.text.BreakIterator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * What the comparison reads in a block, a token or an element: the reading rules in turn, the rules
 * of {@link TokenOfAnElement}, and the rules about numbers and words.
 */
@Service
final class WordsOfAText {

  /**
   * Returns what {@code read} says after each reading rule, in their order. Each rule reads what
   * the rule before it gives. The order is important for a block: an ellipsis is a form blank only
   * while the spaces around it are there.
   */
  String read(Read read) {
    var plain = read.with(new FormOfApostrophesAndQuotes(read).answer());
    return new SpacesAreNoChange(plain).answer();
  }

  /**
   * Returns the token that {@code element} gives: the answer of the first rule of {@link
   * TokenOfAnElement} that applies to it. Null if no rule applies.
   */
  @Nullable Token token(Element element) {
    return new ImageIsOnePiece(element)
        .answer()
        .<Token>map(piece -> piece)
        .or(() -> new FormulaIsOnePiece(element).answer())
        .or(() -> new KeptDeletionIsNotWords(element).answer())
        .orElse(null);
  }

  /** Returns whether {@code element} is a kept deletion, which the comparison does not read. */
  boolean keptDeletion(Element element) {
    return new KeptDeletionIsNotWords(element).answer().isPresent();
  }

  /** Returns the one token that the image of {@code element} is, from its {@code src}. */
  String image(Element element) {
    return Token.Piece.image(element.attribute("src")).text();
  }

  /** Returns {@code num}, what the num of an occurrence says, as the comparison reads it. */
  String num(String num) {
    return new FullStopAfterANumberIsNoChange(num).answer();
  }

  /** Returns whether {@code token}, a token of a block, is a word. */
  boolean word(String token) {
    return new WhatAWordIs(token).answer();
  }

  /**
   * Returns how often each word occurs in {@code text}. A word is a token that has a letter or a
   * digit (what-a-word-is).
   */
  Map<String, Integer> counted(String text) {
    var counts = new HashMap<String, Integer>();
    var breaks = BreakIterator.getWordInstance(Locale.ROOT);
    breaks.setText(text);
    for (int start = breaks.first(), end = breaks.next();
        end != BreakIterator.DONE;
        start = end, end = breaks.next()) {
      var token = text.substring(start, end);
      if (word(token)) {
        counts.merge(token, 1, Integer::sum);
      }
    }
    return counts;
  }

  /** Returns how many words a figure has, with or without an image, and with the words given. */
  int wordsOfAFigure(boolean hasImage, int wordsOfItsCaptionAndDescription) {
    return new WordsOfAFigure(hasImage, wordsOfItsCaptionAndDescription).answer();
  }
}
