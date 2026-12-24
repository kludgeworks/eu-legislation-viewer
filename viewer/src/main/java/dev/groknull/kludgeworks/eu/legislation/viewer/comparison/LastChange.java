// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * What last made a provision that is the same in both texts as it is. The Synopsis shows it beside
 * a neighbour.
 *
 * <p>It is the act that the texts include last, up to the later text, among the acts that the tags
 * of the provision name. The tags are those of the provision, or those of the occurrence that an
 * act put in its form as a whole ({@link Difference.Tag}). A corrigendum is left out. If no such
 * act is included, the provision is as in the original act. {@code WhenItApplies.lastChange} finds
 * it.
 */
@ValueObject
public sealed interface LastChange {

  /**
   * An act last changed the provision.
   *
   * @param act the act
   * @param modification what the act did, as its tag says
   * @param applicability from when the change applies, or null where the act's dates say nothing
   */
  @ValueObject
  record ByAct(ActIdentifier act, Modification modification, @Nullable Applicability applicability)
      implements LastChange {}

  /**
   * No act changed the provision: it is as in the original act.
   *
   * @param applicability from when the original act applies, or null where its dates say nothing
   */
  @ValueObject
  record Original(@Nullable Applicability applicability) implements LastChange {}
}
