// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The version date of a change: the first day of the first version whose text newly tags the
 * changed place with the amending act. The rule point {@link TheVersionDateOfAChange} gives it.
 *
 * @param version the version whose first day is the version date, or null if no version includes
 *     the amending act
 */
@ValueObject
public record VersionDate(@Nullable Version version) {}
