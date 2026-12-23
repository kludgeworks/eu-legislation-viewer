// SPDX-License-Identifier: MIT
/**
 * The model of the catalogue. It is internal to the module: other modules use the API in the base
 * package.
 *
 * <p>It holds the domain services of the catalogue and the rule classes that they ask: {@link
 * TheHistory}, {@link TheVersions}, {@link TheLawOfAnAct}, {@link DatesOfAnAct}, {@link Citations}
 * and {@link PlacesOfAText}.
 */
@DomainRing
@NullMarked
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import org.jmolecules.architecture.onion.simplified.DomainRing;
import org.jspecify.annotations.NullMarked;
