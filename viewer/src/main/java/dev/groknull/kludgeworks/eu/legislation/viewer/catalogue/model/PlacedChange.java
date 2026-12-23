// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * A change and its place in one text: the occurrences of the text that the place is. {@link
 * PlacesOfAText#places} gives the place of each change of an act in a text, by the rules of places.
 *
 * @param change Cellar's amendment
 * @param place the occurrences of the text that its place is
 */
@ValueObject
public record PlacedChange(Amendment change, Location.Found place) {}
