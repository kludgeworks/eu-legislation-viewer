// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import java.time.LocalDate;
import java.util.Map;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The occurrences of a text that a prospective amendment of a day changes: a change that the text
 * includes, and that does not apply on the day yet. Its act applies there from a later day. {@link
 * TheLawOfAnAct#changesThatDoNotApplyYet} gives it, and {@link TheLawOfAnAct#notApplyingYet} gives
 * the act of such a change at each occurrence that a caller asks for.
 *
 * <p>For example, the text of 2018/1862 of 1 August 2022 includes the changes of 2022/1190, which
 * apply from 15 October 2026. On 1 August 2022, Article 3, point 8 is such an occurrence.
 *
 * @param day the day
 * @param byOccurrence the act of the change, by the eId of the occurrence that it changes
 */
@ValueObject
public record Prospective(LocalDate day, Map<String, ActIdentifier> byOccurrence) {

  public Prospective {
    byOccurrence = Map.copyOf(byOccurrence);
  }
}
