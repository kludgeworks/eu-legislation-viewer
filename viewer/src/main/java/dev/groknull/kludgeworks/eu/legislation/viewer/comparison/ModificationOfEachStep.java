// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import org.springframework.core.annotation.Order;

/**
 * A sidenote names each act with what the act did to the occurrence in its step. The first rule
 * that applies to the step gives its modification.
 */
@Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "modification-of-each-step")
interface ModificationOfEachStep extends Rule<ModificationOfEachStep.Facts, Modification> {

  /**
   * The facts that the rules read.
   *
   * @param kind the kind of the difference
   * @param first whether the step is the first step
   * @param last whether the step is the last step
   * @param act the first act of the step
   * @param tagged the modification that the act's tag, or Cellar, gives
   */
  record Facts(Kind kind, boolean first, boolean last, ActIdentifier act, Modification tagged) {}

  /** Corrected: the step of a corrigendum. */
  @Order(10)
  final class StepOfACorrigendum implements ModificationOfEachStep {
    @Override
    public boolean supports(Facts facts) {
      return facts.act().corrigendum();
    }

    @Override
    public Modification answer(Facts facts) {
      return Modification.CORRECTED;
    }
  }

  /** Inserted: the first step of an inserted occurrence. */
  @Order(20)
  final class FirstStepOfAnInsertion implements ModificationOfEachStep {
    @Override
    public boolean supports(Facts facts) {
      return facts.first() && facts.kind() == Kind.INSERTED;
    }

    @Override
    public Modification answer(Facts facts) {
      return Modification.INSERTED;
    }
  }

  /** Deleted: the last step of a deleted occurrence. */
  @Order(30)
  final class LastStepOfADeletion implements ModificationOfEachStep {
    @Override
    public boolean supports(Facts facts) {
      return facts.last() && facts.kind() == Kind.DELETED;
    }

    @Override
    public Modification answer(Facts facts) {
      return Modification.DELETED;
    }
  }

  /**
   * Replaced or renumbered: a different step, as the act's tag says. Else amended: the act inserted
   * words in an occurrence that stays, or deleted words from it.
   */
  @Order(40)
  final class AsTheTagSays implements ModificationOfEachStep {
    @Override
    public Modification answer(Facts facts) {
      var tagged = facts.tagged();
      return tagged == Modification.REPLACED || tagged == Modification.RENUMBERED
          ? tagged
          : Modification.AMENDED;
    }
  }
}
