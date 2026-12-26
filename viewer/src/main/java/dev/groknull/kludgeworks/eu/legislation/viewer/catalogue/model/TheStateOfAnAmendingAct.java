// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.State;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.List;

/**
 * How does an amending act stand on a day. An amending act stands as its changes stand on that day.
 * A change that applies provisionally is a change that applies. The first case that is true gives
 * the answer.
 */
public record TheStateOfAnAmendingAct(List<State> states) implements Rule<State> {

  public TheStateOfAnAmendingAct {
    states = List.copyOf(states);
  }

  @Override
  public State answer() {
    if (states.contains(State.NOT_IN_FORCE)) {
      return State.NOT_IN_FORCE;
    }
    var applies = count(State.APPLIES) + count(State.APPLIES_PROVISIONALLY);
    if (applies > 0 && count(State.NOT_APPLYING) > 0) {
      return State.IN_PART;
    }
    if (count(State.NOT_KNOWN) > 0) {
      return State.NOT_KNOWN;
    }
    if (applies == 0) {
      return State.NOT_APPLYING;
    }
    return states.contains(State.APPLIES) ? State.APPLIES : State.APPLIES_PROVISIONALLY;
  }

  private long count(State state) {
    return states.stream().filter(each -> each == state).count();
  }
}
