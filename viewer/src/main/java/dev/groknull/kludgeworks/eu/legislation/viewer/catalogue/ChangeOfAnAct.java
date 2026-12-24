// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.time.LocalDate;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * A change of an amending act at a place.
 *
 * @param amending the amending act
 * @param placeDays the days that Cellar gives for the place. Empty for the act as a whole.
 */
@ValueObject
public record ChangeOfAnAct(ActIdentifier amending, Set<LocalDate> placeDays) {

  public ChangeOfAnAct {
    placeDays = Set.copyOf(placeDays);
  }
}
