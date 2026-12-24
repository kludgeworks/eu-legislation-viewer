// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.TokenOfAnElement.ImageIsOnePiece;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.TokenOfAnElement.KeptDeletionIsNotWords;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.TokenOfAnElement.Token;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.FullStopAfterANumberIsNoChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.Read;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.ReadingRule;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.WhatAWordIs;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.WordsOfAFigure;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.text.BreakIterator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * What the comparison reads in a block, a token or an element: the rules of {@link ReadingRule} in
 * turn, the rules of {@link TokenOfAnElement}, and the rules about numbers and words.
 */
@Service
final class WordsOfAText {
  private final List<ReadingRule> rules;
  private final List<TokenOfAnElement> tokens;
  private final ImageIsOnePiece image;
  private final KeptDeletionIsNotWords keptDeletion;
  private final FullStopAfterANumberIsNoChange fullStop;
  private final WhatAWordIs word;
  private final WordsOfAFigure figure;

  /**
   * Keeps the rules. Spring sorts the rules of a point by their order.
   *
   * @param rules the reading rules
   * @param tokens the rules of which token an element gives
   * @param image the rule image-is-one-piece
   * @param keptDeletion the rule kept-deletion-is-not-words
   * @param fullStop the rule full-stop-after-a-number-is-no-change
   * @param word the rule what-a-word-is
   * @param figure the rule words-of-a-figure
   */
  WordsOfAText(
      List<ReadingRule> rules,
      List<TokenOfAnElement> tokens,
      ImageIsOnePiece image,
      KeptDeletionIsNotWords keptDeletion,
      FullStopAfterANumberIsNoChange fullStop,
      WhatAWordIs word,
      WordsOfAFigure figure) {
    this.rules = List.copyOf(rules);
    this.tokens = List.copyOf(tokens);
    this.image = image;
    this.keptDeletion = keptDeletion;
    this.fullStop = fullStop;
    this.word = word;
    this.figure = figure;
  }

  /**
   * Returns what {@code read} says after each reading rule, in their order. Each rule reads what
   * the rule before it gives. A rule that does not apply to that reading leaves it as it is.
   */
  String read(Read read) {
    var reading = read;
    for (var rule : rules) {
      if (rule.supports(reading)) {
        reading = reading.with(rule.answer(reading));
      }
    }
    return reading.text();
  }

  /**
   * Returns the token that {@code element} gives: the answer of the first rule of {@link
   * TokenOfAnElement} that applies to it. Null if no rule applies.
   */
  @Nullable Token token(Element element) {
    for (var rule : tokens) {
      if (rule.supports(element)) {
        return rule.answer(element);
      }
    }
    return null;
  }

  /** Returns whether {@code element} is a kept deletion, which the comparison does not read. */
  boolean keptDeletion(Element element) {
    return keptDeletion.supports(element);
  }

  /** Returns the one token that the image of {@code element} is, from its {@code src}. */
  String image(Element element) {
    return image.answer(element).text();
  }

  /** Returns {@code num}, what the num of an occurrence says, as the comparison reads it. */
  String num(String num) {
    return fullStop.answer(num);
  }

  /** Returns whether {@code token}, a token of a block, is a word. */
  boolean word(String token) {
    return word.answer(token);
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
    return figure.answer(new WordsOfAFigure.Facts(hasImage, wordsOfItsCaptionAndDescription));
  }
}
