// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.State;
import java.util.List;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.core.annotation.Order;

/**
 * The rule point "how does an amending act stand on a day". An amending act stands as its changes
 * stand on that day. A change that applies provisionally is a change that applies. Each case of the
 * rule is a class here. The first case that is true gives the answer.
 */
@Kludgement(group = RuleGroup.THE_STATE_ON_A_DAY, name = "the-state-of-an-amending-act")
public interface HowAnAmendingActStands extends Rule<HowAnAmendingActStands.Facts, State> {

  /**
   * The states of the changes of the amending act on one day.
   *
   * @param states the state of each change
   * @param applies how many changes apply, or apply provisionally
   * @param notApplying how many changes do not apply yet
   * @param notKnown how many changes have a state that is not known
   */
  @ValueObject
  record Facts(List<State> states, int applies, int notApplying, int notKnown) {
    public Facts {
      states = List.copyOf(states);
    }
  }

  /** If a change is not yet in force, the act is not yet in force. */
  @Order(10)
  final class AChangeIsNotInForce implements HowAnAmendingActStands {
    @Override
    public boolean supports(Facts facts) {
      return facts.states().contains(State.NOT_IN_FORCE);
    }

    @Override
    public State answer(Facts facts) {
      return State.NOT_IN_FORCE;
    }
  }

  /** Else, if a change applies and a change does not apply yet, the act applies in part. */
  @Order(20)
  final class SomeApplyAndSomeDoNot implements HowAnAmendingActStands {
    @Override
    public boolean supports(Facts facts) {
      return facts.applies() > 0 && facts.notApplying() > 0;
    }

    @Override
    public State answer(Facts facts) {
      return State.IN_PART;
    }
  }

  /** Else, if the state of a change is not known, the state of the act is not known. */
  @Order(30)
  final class AChangeIsNotKnown implements HowAnAmendingActStands {
    @Override
    public boolean supports(Facts facts) {
      return facts.notKnown() > 0;
    }

    @Override
    public State answer(Facts facts) {
      return State.NOT_KNOWN;
    }
  }

  /** Else, if no change applies, the act does not apply yet. */
  @Order(40)
  final class NoChangeApplies implements HowAnAmendingActStands {
    @Override
    public boolean supports(Facts facts) {
      return facts.applies() == 0;
    }

    @Override
    public State answer(Facts facts) {
      return State.NOT_APPLYING;
    }
  }

  /**
   * Else each change applies, and the act applies. The act applies provisionally if each change
   * that applies applies provisionally.
   */
  @Order(50)
  final class EachChangeApplies implements HowAnAmendingActStands {
    @Override
    public State answer(Facts facts) {
      return facts.states().contains(State.APPLIES) ? State.APPLIES : State.APPLIES_PROVISIONALLY;
    }
  }
}
