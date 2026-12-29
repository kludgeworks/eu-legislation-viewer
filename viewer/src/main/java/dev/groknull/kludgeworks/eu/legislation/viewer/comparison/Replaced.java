// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * One replacement that Cellar records, at the occurrences of two texts where it is.
 *
 * @param places the eIds of those occurrences, in the earlier text and in the later text
 */
@ValueObject
public record Replaced(Set<String> places) {
  public Replaced {
    places = Set.copyOf(places);
  }
}
