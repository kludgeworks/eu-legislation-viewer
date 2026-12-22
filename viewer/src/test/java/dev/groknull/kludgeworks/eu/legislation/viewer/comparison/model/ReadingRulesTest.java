// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.FormOfApostrophesAndQuotes;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.Read;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.SpacesAreNoChange;
import org.junit.jupiter.api.Test;

/** The reading rules: each rule alone, and the order in which they apply. */
class ReadingRulesTest {

  @Test
  void aRuleReadsAloneWithoutTheOthers() {
    assertThat(new SpacesAreNoChange().read(new Read.Block("DOB: 30 March 1977")))
        .isEqualTo("DOB:30March1977");
    assertThat(new FormOfApostrophesAndQuotes().read(new Read.Token("institution’s")))
        .isEqualTo("institution's");
  }

  @Test
  void theRulesApplyInTheOrderOfTheList() {
    assertThat(WhatCountsAsADifference.READING)
        .extracting(rule -> rule.getClass().getSimpleName())
        .containsExactly("FormOfApostrophesAndQuotes", "SpacesAreNoChange");
  }

  @Test
  void aFormBlankBetweenSpacesIsNoChangeBecauseTheFormRuleReadsFirst() {
    var block = new Read.Block("Mass in running order: … kg");
    assertThat(WhatCountsAsADifference.read(block)).isEqualTo("Massinrunningorder:kg");
    var otherOrder =
        new FormOfApostrophesAndQuotes().read(block.with(new SpacesAreNoChange().read(block)));
    assertThat(otherOrder).isEqualTo("Massinrunningorder:…kg");
  }
}
