// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * When each change that a comparison asked for applies, asked in one time.
 *
 * @param asked the changes that were asked
 * @param applying when each change applies. A change without an answer is not in it.
 */
@ValueObject
public record WhenChangesApply(Set<ChangeOfAnAct> asked, Map<ChangeOfAnAct, Applying> applying) {

  public WhenChangesApply {
    asked = Set.copyOf(asked);
    applying = Map.copyOf(applying);
  }

  /**
   * Returns when the change of {@code amending} at a place with {@code placeDays} applies. Empty if
   * the catalogue has no answer.
   *
   * @throws IllegalArgumentException if the change was not asked
   */
  public Optional<Applying> of(ActIdentifier amending, Set<LocalDate> placeDays) {
    var change = new ChangeOfAnAct(amending, placeDays);
    if (!asked.contains(change)) {
      throw new IllegalArgumentException(change + " is not one of the changes that were asked");
    }
    return Optional.ofNullable(applying.get(change));
  }
}
