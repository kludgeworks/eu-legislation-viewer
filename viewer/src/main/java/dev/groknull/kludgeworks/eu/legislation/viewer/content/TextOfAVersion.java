// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The version and the language of a stored text.
 *
 * @param celex the CELEX number of the version
 * @param language the language of the text
 */
@ValueObject
public record TextOfAVersion(String celex, Language language) {}
