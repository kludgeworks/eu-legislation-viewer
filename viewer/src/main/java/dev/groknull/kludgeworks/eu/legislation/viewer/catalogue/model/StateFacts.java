// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import java.util.List;
import java.util.Objects;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The facts that the rules of the state on a day read ({@link TheStateOnADay.StateRule}): the days
 * that they compare a day with, and the facts that a state has.
 *
 * @param days the days that the rules compare a day with
 * @param applying when the act, or the change, applies. Null if Cellar has no dates of the act, and
 *     no one day for the change.
 * @param inFull the date from which the whole act applies, for the act on its own. Null for one
 *     change, or if the data does not tell it.
 * @param provisional the date from which the act, or the change, applies provisionally, with the
 *     clause that sets it. Null if it does not. Its day is {@link TheStateOnADay.Days#provisional}.
 * @param repealedBy the acts that repealed the act on its own. Empty for one change.
 */
@ValueObject
record StateFacts(
    TheStateOnADay.Days days,
    @Nullable Applying applying,
    @Nullable ActDate inFull,
    @Nullable ActDate provisional,
    List<ActIdentifier> repealedBy) {

  StateFacts {
    if (!Objects.equals(provisional == null ? null : provisional.date(), days.provisional())) {
      throw new IllegalArgumentException(
          "The provisional date " + provisional + " is not on the day " + days.provisional());
    }
    repealedBy = List.copyOf(repealedBy);
  }
}
