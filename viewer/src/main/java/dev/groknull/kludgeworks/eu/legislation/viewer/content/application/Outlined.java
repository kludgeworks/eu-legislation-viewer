// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Outlines;

/**
 * The outline and the tags of a text, as the store keeps them: made one time, when the text is
 * stored. One read of the store and one entry of the cache give both.
 *
 * @param outline the outline of the text ({@link Outlines#of})
 * @param tags the tags of the text ({@link Tagging#of})
 */
public record Outlined(Outline outline, Tagging tags) {

  /**
   * Returns the outline and the tags of {@code text}.
   *
   * @param text the element of a text, {@code legalText}
   */
  public static Outlined of(Element text) {
    return new Outlined(Outlines.of(text), Tagging.of(text));
  }
}
