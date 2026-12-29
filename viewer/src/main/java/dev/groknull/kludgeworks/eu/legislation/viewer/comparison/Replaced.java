// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * An occurrence of each of two texts at which one replacement that Cellar records is found.
 *
 * @param earlier the eId of the occurrence of the earlier text, which the later text does not have
 * @param later the eId of the occurrence of the later text
 */
@ValueObject
public record Replaced(String earlier, String later) {}
