// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The cells of two rows pair by column while the two rows have the same number of cells. Else they
 * pair by likeness. The answer is whether the cells of the two rows pair by column.
 */
@Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "the-same-cell-in-each-text")
public final class TheSameCellInEachText implements Rule<TheSameCellInEachText.Facts, Boolean> {

  /**
   * The facts that the rule reads.
   *
   * @param earlierCells how many cells the row of the earlier text has
   * @param laterCells how many cells the row of the later text has
   */
  @ValueObject
  public record Facts(int earlierCells, int laterCells) {}

  @Override
  public Boolean answer(TheSameCellInEachText.Facts facts) {
    return facts.earlierCells() == facts.laterCells();
  }
}
