// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;

/**
 * The answer is whether the cells of the two rows pair by column.
 *
 * {@snippet
 *  lang="properties" file="comparison/who-made-a-change.feature" region="the-same-cell-in-each-text"
 * }
 */
public record TheSameCellInEachText(int earlierCells, int laterCells) implements Rule<Boolean> {

  @Override
  public Boolean answer() {
    return earlierCells == laterCells;
  }
}
