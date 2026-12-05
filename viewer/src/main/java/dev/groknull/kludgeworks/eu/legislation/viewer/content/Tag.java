// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * A tag of a consolidated text: the act that changed a part of the text, and what the act did. The
 * converter keeps the tags as legal-text {@code tag}, {@code changed} and {@code deleted}.
 *
 * @param act the amending act, as its CELEX. For example, {@code 32017R0815}.
 * @param modification what the act did
 * @param whole true if the tag is on a whole occurrence: it is a {@code tag} child of the
 *     occurrence, or of a kept deletion that holds occurrences. False if the tag is on a part of an
 *     occurrence, for example a row, a paragraph without a number or some words.
 */
@ValueObject
public record Tag(String act, Modification modification, boolean whole) {}
