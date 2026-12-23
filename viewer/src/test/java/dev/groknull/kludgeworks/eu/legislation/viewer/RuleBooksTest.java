// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueRuleBook;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonRuleBook;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;

class RuleBooksTest {

  @Test
  void startsTheContextOfTheCatalogue() {
    assertThat(RuleBooks.catalogue(CatalogueRuleBook.class)).isNotNull();
  }

  @Test
  void startsTheContextOfTheComparison() {
    assertThat(RuleBooks.comparison(ComparisonRuleBook.class)).isNotNull();
  }

  @Test
  void theSeamOfTheComparisonHasNoServiceOfTheCatalogue() {
    assertThat(ComparisonRuleBook.seam(Differ.class)).isNotNull();
    assertThatThrownBy(() -> ComparisonRuleBook.seam(TheVersions.class))
        .isInstanceOf(NoSuchBeanDefinitionException.class);
  }
}
