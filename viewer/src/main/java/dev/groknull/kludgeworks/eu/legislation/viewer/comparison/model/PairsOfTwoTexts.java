// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.Pair;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.SiblingRule;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.Siblings;
import java.util.ArrayList;
import java.util.List;
import org.jmolecules.ddd.annotation.Service;

/** Which occurrences of two texts pair: the rules of {@link SiblingRule}, in turn. */
@Service
final class PairsOfTwoTexts {
  private final List<SiblingRule> rules;

  /**
   * Keeps the sibling rules in their order.
   *
   * @param rules the sibling rules, which Spring sorts by their order
   */
  PairsOfTwoTexts(List<SiblingRule> rules) {
    this.rules = List.copyOf(rules);
  }

  /**
   * Returns the pairs among {@code siblings} that the sibling rules make, in their order. Each rule
   * gets a copy of the pairs so far, and its pairs are added. A rule that does not apply to those
   * facts adds no pairs.
   */
  List<Pair> amongSiblings(Siblings siblings) {
    var pairs = new ArrayList<Pair>();
    for (var rule : rules) {
      var facts = new SiblingRule.Facts(siblings, List.copyOf(pairs));
      if (rule.supports(facts)) {
        pairs.addAll(rule.answer(facts));
      }
    }
    return pairs;
  }
}
