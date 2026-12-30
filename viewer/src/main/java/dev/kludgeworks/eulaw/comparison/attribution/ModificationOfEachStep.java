// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.attribution;

import dev.kludgeworks.eulaw.catalogue.ActIdentifier;
import dev.kludgeworks.eulaw.comparison.Difference.Kind;
import dev.kludgeworks.eulaw.content.Modification;
import dev.kludgeworks.eulaw.rules.Rule;
import java.util.List;
import java.util.Map;

/**
 * {@snippet
 *  lang="properties" file="comparison/who-made-a-change.feature" region="modification-of-each-step"
 * }
 *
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
    if (acts.getFirst().corrigendum()) {
      return Modification.CORRECTED;
    }
    if (first && kind == Kind.INSERTED) {
      return Modification.INSERTED;
    }
    if (last && kind == Kind.DELETED) {
      return Modification.DELETED;
    }
    var tagged = made.get(acts.getFirst());
    return tagged == Modification.REPLACED || tagged == Modification.RENUMBERED
        ? tagged
        : Modification.AMENDED;
  }
}
