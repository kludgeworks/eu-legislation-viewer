// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The outline and the tags of a text, as the store keeps them: made one time, when the text is
 * stored. One read of the store gives both, so that they are always of the same text.
 *
 * @param outline the outline of the text
 * @param tags the tags of the text ({@link TheTagsOfAText#of})
 */
@ValueObject
public record Outlined(Outline outline, Tagging tags) {}
