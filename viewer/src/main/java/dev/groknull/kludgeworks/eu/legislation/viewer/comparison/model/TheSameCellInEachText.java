// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;

/**
 * The cells of two rows pair by column while the two rows have the same number of cells. Else they
 * pair by likeness. The answer is whether the cells of the two rows pair by column.
 *
 * @param earlierCells how many cells the row of the earlier text has
 * @param laterCells how many cells the row of the later text has
 */
public record TheSameCellInEachText(int earlierCells, int laterCells) implements Rule<Boolean> {

  @Override
  public Boolean answer() {
    return earlierCells == laterCells;
  }
}
