// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.util.ArrayList;
import java.util.List;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The acts for which the text of a day is not the law.
 *
 * @param deferred the deferred application of the act itself, or null if it has none on the day
 * @param divergences the pending and the prospective amendments of the day, in the order of the day
 *     on which they start
 */
@ValueObject
public record NotTheLaw(@Nullable DeferredApplication deferred, List<Divergence> divergences) {
  public NotTheLaw {
    divergences = List.copyOf(divergences);
  }

  /** Returns the acts: {@code itself} if its application is deferred, then the amending acts. */
  public List<ActIdentifier> acts(ActIdentifier itself) {
    var acts = new ArrayList<ActIdentifier>();
    if (deferred != null) {
      acts.add(itself);
    }
    divergences.forEach(each -> acts.add(each.act()));
    return acts;
  }
}
