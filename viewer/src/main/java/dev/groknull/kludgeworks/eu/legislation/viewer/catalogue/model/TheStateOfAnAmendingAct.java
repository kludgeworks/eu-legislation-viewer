// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.State;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.List;

/**
 * How does an amending act stand on a day. An amending act stands as its changes stand on that day.
 * A change that applies provisionally is a change that applies. The first case that is true gives
 * the answer.
 *
 * @param states the state of each change
 * @param applies how many changes apply, or apply provisionally
 * @param notApplying how many changes do not apply yet
 * @param notKnown how many changes have a state that is not known
 */
public record TheStateOfAnAmendingAct(
    List<State> states, int applies, int notApplying, int notKnown) implements Rule<State> {

  public TheStateOfAnAmendingAct {
    states = List.copyOf(states);
  }

  @Override
  public State answer() {
    // If a change is not yet in force, the act is not yet in force.
    if (states.contains(State.NOT_IN_FORCE)) {
      return State.NOT_IN_FORCE;
    }
    // Else, if a change applies and a change does not apply yet, the act applies in part.
    if (applies > 0 && notApplying > 0) {
      return State.IN_PART;
    }
    // Else, if the state of a change is not known, the state of the act is not known.
    if (notKnown > 0) {
      return State.NOT_KNOWN;
    }
    // Else, if no change applies, the act does not apply yet.
    if (applies == 0) {
      return State.NOT_APPLYING;
    }
    // Else each change applies, and the act applies. The act applies provisionally if each change
    // that applies applies provisionally.
    return states.contains(State.APPLIES) ? State.APPLIES : State.APPLIES_PROVISIONALLY;
  }
}
