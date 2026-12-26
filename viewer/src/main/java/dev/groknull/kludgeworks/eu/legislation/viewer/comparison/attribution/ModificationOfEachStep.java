// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.List;
import java.util.Map;

/**
 * A sidenote names each act with what the act did to the occurrence in its step. A step with more
 * than one act has the modification of its first act. The first rule that applies to the step gives
 * its modification.
 *
 * @param kind the kind of the difference
 * @param first whether the step is the first step
 * @param last whether the step is the last step
 * @param acts the acts of the step, in the order of the step
 * @param made the modification that the tag of each act, or Cellar, gives
 */
record ModificationOfEachStep(
    Kind kind,
    boolean first,
    boolean last,
    List<ActIdentifier> acts,
    Map<ActIdentifier, Modification> made)
    implements Rule<Modification> {
  ModificationOfEachStep {
    acts = List.copyOf(acts);
    made = Map.copyOf(made);
  }

  @Override
  public Modification answer() {
    // Corrected: the step of a corrigendum.
    if (acts.getFirst().corrigendum()) {
      return Modification.CORRECTED;
    }
    // Inserted: the first step of an inserted occurrence.
    if (first && kind == Kind.INSERTED) {
      return Modification.INSERTED;
    }
    // Deleted: the last step of a deleted occurrence.
    if (last && kind == Kind.DELETED) {
      return Modification.DELETED;
    }
    // Replaced or renumbered: a different step, as the act's tag says. Else amended: the act
    // inserted words in an occurrence that stays, or deleted words from it.
    var tagged = made.get(acts.getFirst());
    return tagged == Modification.REPLACED || tagged == Modification.RENUMBERED
        ? tagged
        : Modification.AMENDED;
  }
}
