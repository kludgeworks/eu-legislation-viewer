// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The changes that do not apply on a day yet, at each occurrence that was asked: the answer of the
 * rule "changes that do not apply yet" for each eId.
 *
 * @param day the day
 * @param asked the eIds of the occurrences that were asked
 * @param acts the act of the change that does not apply yet, by eId. An eId without such a change
 *     is not in it.
 */
@ValueObject
public record ChangesNotApplyingYet(
    LocalDate day, Set<String> asked, Map<String, ActIdentifier> acts) {

  public ChangesNotApplyingYet {
    asked = Set.copyOf(asked);
    acts = Map.copyOf(acts);
  }

  /**
   * Returns the act of the change at {@code eId} that does not apply on the day yet. Empty if each
   * change there applies.
   *
   * @throws IllegalArgumentException if {@code eId} was not asked
   */
  public Optional<ActIdentifier> at(String eId) {
    if (!asked.contains(eId)) {
      throw new IllegalArgumentException(eId + " is not one of the occurrences that were asked");
    }
    return Optional.ofNullable(acts.get(eId));
  }
}
