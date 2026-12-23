// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.util.List;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * What a comparison of the law on two days covers, as the rules give it: the amending acts between
 * the two texts, and the history of the one provision that the comparison is limited to. {@code
 * TheHistory.comparedDays} gives it. A page only puts it into words.
 *
 * @param overTime what the rules tell of the act for each day
 * @param acts the amending acts between the two texts, in the order of the versions. For one
 *     provision, those of them that changed the provision.
 * @param provision the history of the provision on the later day. Null if the comparison is of the
 *     whole text, or if the later text is not built.
 */
@ValueObject
public record ComparedDays(
    ActOverTime overTime, List<ActIdentifier> acts, @Nullable ProvisionOnADay provision) {

  public ComparedDays {
    acts = List.copyOf(acts);
  }
}
