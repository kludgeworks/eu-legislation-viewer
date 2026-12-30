// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content.model;

import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.Tagging;
import org.springframework.stereotype.Service;

/** Reads the tags of a text ({@link TagsOfAnOccurrenceRule}). */
@Service
public final class TheTagsOfAText {

  /**
   * Returns the tags of {@code text}, by the part of the text that each tag is on, and the tags of
   * each occurrence.
   *
   * @param text the element of a text, {@code legalText}
   */
  public Tagging of(Element text) {
    return new TagsOfAnOccurrenceRule(text).answer();
  }
}
