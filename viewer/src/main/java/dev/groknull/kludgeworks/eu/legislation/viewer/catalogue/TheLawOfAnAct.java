// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheTextAndTheLawOnADay.Differs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheTextAndTheLawOnADay.PlaceDivergenceRule;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.plugin.core.PluginRegistry;

/**
 * Asks the rule points about the text and the law of one act: how the text differs from the law at
 * a place. It gives the facts to the points. It decides nothing about the law.
 */
@Service
public class TheLawOfAnAct {

  private final PluginRegistry<PlaceDivergenceRule, PlaceDivergenceRule.Facts> placeDivergence;

  TheLawOfAnAct(List<PlaceDivergenceRule> placeDivergence) {
    this.placeDivergence = PluginRegistry.of(placeDivergence);
  }

  /**
   * Returns how the text differs from the law at a place: the answer of the first rule of {@link
   * PlaceDivergenceRule} that applies. Empty if no rule applies.
   *
   * @param placeDate the place date, if it counts ({@link
   *     TheTextAndTheLawOnADay#aPlaceDateTheActCanApplyFrom}), else null
   * @param versionDate the version whose first day is the version date, or null if no version
   *     includes the act
   */
  public Optional<Differs> placeDivergence(
      @Nullable ActDate placeDate, @Nullable Version versionDate) {
    var facts = new PlaceDivergenceRule.Facts(placeDate, versionDate);
    return placeDivergence.getPluginFor(facts).map(rule -> rule.answer(facts));
  }
}
