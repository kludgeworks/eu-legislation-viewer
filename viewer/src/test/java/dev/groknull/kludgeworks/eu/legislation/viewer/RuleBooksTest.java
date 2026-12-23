// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueRuleBook;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application.ComparisonRuleBook;
import org.junit.jupiter.api.Test;

class RuleBooksTest {

  @Test
  void startsTheContextOfTheCatalogue() {
    assertThat(RuleBooks.catalogue(CatalogueRuleBook.class)).isNotNull();
  }

  @Test
  void startsTheContextOfTheComparison() {
    assertThat(RuleBooks.comparison(ComparisonRuleBook.class)).isNotNull();
  }
}
