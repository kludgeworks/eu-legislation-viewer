// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeAChange.CellAttributionResult;
import java.util.List;
import java.util.Map;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.core.annotation.Order;

/**
 * The tags of a cell or a row name the acts that made its change. Cellar gives no act as the act
 * that made the change of a cell or a row: Cellar records an amendment for an occurrence, not for a
 * cell. The answer is who made the cell or the row, and the text where its change first appears if
 * nothing names an act. The first rule that applies gives the answer.
 */
@Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "tags-name-the-acts-of-a-cell")
interface TagsNameTheActsOfACell extends Rule<TagsNameTheActsOfACell.Facts, CellAttributionResult> {

  /**
   * The facts that the rules read.
   *
   * @param ofEachStep what the tags of the cell or the row name in each step, by the version of the
   *     later text of the step, oldest first. These name no act from Cellar.
   * @param byCellar the acts that Cellar's amendments of the occurrence name, if they are between
   *     the two texts
   */
  @ValueObject
  record Facts(List<Map.Entry<Version, Attribution>> ofEachStep, List<ActIdentifier> byCellar) {
    public Facts {
      ofEachStep = List.copyOf(ofEachStep);
      byCellar = List.copyOf(byCellar);
    }

    /** Returns the steps that the tags name in each step, oldest first. */
    List<Attribution.Step> named() {
      return ofEachStep.stream().flatMap(step -> step.getValue().steps().stream()).toList();
    }
  }

  /**
   * In each step, the acts that the tags of the cell or the row in the later text of the step name.
   */
  @Order(10)
  final class TheTagsOfEachStep implements TagsNameTheActsOfACell {
    @Override
    public boolean supports(Facts facts) {
      return !facts.named().isEmpty();
    }

    @Override
    public CellAttributionResult answer(Facts facts) {
      return new CellAttributionResult(Attribution.inSteps(facts.named()), null);
    }
  }

  /**
   * If no tag names an act, Cellar's acts for the occurrence are the acts of which one made the
   * change.
   */
  @Order(20)
  final class TheActsOfCellar implements TagsNameTheActsOfACell {
    @Override
    public boolean supports(Facts facts) {
      return !facts.byCellar().isEmpty();
    }

    @Override
    public CellAttributionResult answer(Facts facts) {
      return new CellAttributionResult(Attribution.oneOf(facts.byCellar()), null);
    }
  }

  /**
   * If Cellar names no act, and the cell changed in one step, the acts of which one made that step
   * are those of the cell.
   */
  @Order(30)
  final class TheActsOfItsOneStep implements TagsNameTheActsOfACell {
    @Override
    public boolean supports(Facts facts) {
      return facts.ofEachStep().size() == 1
          && !facts.ofEachStep().getFirst().getValue().candidates().isEmpty();
    }

    @Override
    public CellAttributionResult answer(Facts facts) {
      return new CellAttributionResult(
          Attribution.oneOf(facts.ofEachStep().getFirst().getValue().candidates()), null);
    }
  }

  /** Else no act is named, and the change first appears in the text of the first step. */
  @Order(40)
  final class NoActIsNamed implements TagsNameTheActsOfACell {
    @Override
    public CellAttributionResult answer(Facts facts) {
      return new CellAttributionResult(
          Attribution.NONE,
          facts.ofEachStep().isEmpty() ? null : facts.ofEachStep().getFirst().getKey());
    }
  }
}
