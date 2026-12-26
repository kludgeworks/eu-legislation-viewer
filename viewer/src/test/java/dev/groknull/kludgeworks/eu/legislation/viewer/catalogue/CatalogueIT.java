// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.TestcontainersConfiguration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;

/**
 * Tests acts through the module's API, kept in Postgres in a container. The module reads an act
 * from Cellar the first time and from the store after that. Cellar is {@link OneActCellar}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import({TestcontainersConfiguration.class, OneActCellar.class})
class CatalogueIT {
  static final ActIdentifier UNKNOWN = new ActIdentifier("32099R9999");

  @Autowired Acts acts;
  @Autowired OneActCellar cellar;
  @Autowired ApplicationContext context;

  @Test
  void findsTheRuleBookOfTheCatalogue() {
    assertThat(context.getBeansOfType(CatalogueConfiguration.class)).hasSize(1);
  }

  @Test
  void keepsAnActReadFromCellarWhole() {
    var read = acts.find(OneActCellar.CELEX);
    var askedForTheFirst = List.copyOf(cellar.asked);
    var kept = acts.find(OneActCellar.CELEX);

    assertThat(read).hasValue(OneActCellar.ACT);
    assertThat(kept).hasValue(OneActCellar.ACT);
    assertThat(cellar.asked).containsExactlyElementsOf(askedForTheFirst);
  }

  @Test
  void findsAKeptActByItsEli() {
    acts.find(OneActCellar.CELEX);

    assertThat(acts.find(OneActCellar.ELI)).hasValue(OneActCellar.ACT);
    assertThat(cellar.asked).doesNotContain("ELI " + OneActCellar.ELI);
  }

  @Test
  void findsAnActByTheCelexNumberOfOneOfItsConsolidatedVersions() {
    assertThat(acts.findByVersion("02015R1998-20260322")).hasValue(OneActCellar.ACT);
    assertThat(acts.findByVersion("02099R9999-20260322")).isEmpty();
  }

  @Test
  void keepsNothingCellarDoesntHave() {
    assertThat(acts.find(UNKNOWN)).isEmpty();
    assertThat(acts.find(UNKNOWN)).isEmpty();
    assertThat(cellar.asked).containsSubsequence(UNKNOWN.celex(), UNKNOWN.celex());
  }
}
