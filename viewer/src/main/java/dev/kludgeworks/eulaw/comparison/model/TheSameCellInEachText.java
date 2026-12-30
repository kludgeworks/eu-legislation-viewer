// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import dev.kludgeworks.eulaw.rules.Rule;

/**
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
