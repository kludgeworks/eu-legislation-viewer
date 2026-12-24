// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import org.springframework.stereotype.Service;

/** Reads the tags of a text ({@link TagsOfAnOccurrenceRule}). */
@Service
public final class TheTagsOfAText {
  private final TagsOfAnOccurrenceRule rule;

  TheTagsOfAText(TagsOfAnOccurrenceRule rule) {
    this.rule = rule;
  }

  /**
   * Returns the tags of {@code text}, by the part of the text that each tag is on, and the tags of
   * each occurrence.
   *
   * @param text the element of a text, {@code legalText}
   */
  public Tagging of(Element text) {
    return rule.answer(text);
  }
}
