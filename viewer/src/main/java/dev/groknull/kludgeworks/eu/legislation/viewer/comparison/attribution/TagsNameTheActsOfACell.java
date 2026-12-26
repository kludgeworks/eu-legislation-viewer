// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeAChange.CellAttributionResult;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.List;
import java.util.Map;

/**
 * The tags of a cell or a row name the acts that made its change. Cellar gives no act as the act
 * that made the change of a cell or a row: Cellar records an amendment for an occurrence, not for a
 * cell. The answer is who made the cell or the row, and the text where its change first appears if
 * nothing names an act. The first rule that applies gives the answer.
 *
 * @param ofEachStep what the tags of the cell or the row name in each step, by the version of the
 *     later text of the step, oldest first. These name no act from Cellar.
 * @param byCellar the acts that Cellar's amendments of the occurrence name, if they are between the
 *     two texts
 */
record TagsNameTheActsOfACell(
    List<Map.Entry<Version, Attribution>> ofEachStep, List<ActIdentifier> byCellar)
    implements Rule<CellAttributionResult> {
  TagsNameTheActsOfACell {
    ofEachStep = List.copyOf(ofEachStep);
    byCellar = List.copyOf(byCellar);
  }

  @Override
  public CellAttributionResult answer() {
    var named = named();
    if (!named.isEmpty()) {
      return new CellAttributionResult(Attribution.inSteps(named), null);
    }
    if (!byCellar.isEmpty()) {
      return new CellAttributionResult(Attribution.oneOf(byCellar), null);
    }
    if (ofEachStep.size() == 1 && !ofEachStep.getFirst().getValue().candidates().isEmpty()) {
      return new CellAttributionResult(
          Attribution.oneOf(ofEachStep.getFirst().getValue().candidates()), null);
    }
    return new CellAttributionResult(
        Attribution.NONE, ofEachStep.isEmpty() ? null : ofEachStep.getFirst().getKey());
  }

  /** Returns the steps that the tags name in each step, oldest first. */
  private List<Attribution.Step> named() {
    return ofEachStep.stream().flatMap(step -> step.getValue().steps().stream()).toList();
  }
}
