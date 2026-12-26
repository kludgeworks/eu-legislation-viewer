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
 */
public record TheStateOfAnAmendingAct(List<State> states) implements Rule<State> {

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
    var applies = count(State.APPLIES) + count(State.APPLIES_PROVISIONALLY);
    if (applies > 0 && count(State.NOT_APPLYING) > 0) {
      return State.IN_PART;
    }
    // Else, if the state of a change is not known, the state of the act is not known.
    if (count(State.NOT_KNOWN) > 0) {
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

  private long count(State state) {
    return states.stream().filter(each -> each == state).count();
  }
}
