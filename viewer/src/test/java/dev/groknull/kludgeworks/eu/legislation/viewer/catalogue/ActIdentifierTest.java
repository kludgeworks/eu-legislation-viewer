// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import org.junit.jupiter.api.Test;

/**
 * Tests CELEX numbers as Cellar has them. The rules come from the EUR-Lex page "How CELEX numbers
 * are composed".
 */
class ActIdentifierTest {
  private final Citations citations = RuleBooks.catalogue(Citations.class);

  @Test
  void takesAnyActsCelexNumber() {
    assertThat(ActIdentifier.isCelex("32015R1998")).isTrue();
    assertThat(ActIdentifier.isCelex("32015R1998R(01)")).isTrue();
    assertThat(ActIdentifier.isCelex("12003T/ACT")).isTrue();
    assertThat(ActIdentifier.isCelex("C2021/522A/01")).isTrue();
    assertThat(ActIdentifier.isCelex("C/2025/03118")).isTrue();
    // This number is malformed in Cellar's own data. Cellar, not this check, says if an act has it.
    assertThat(ActIdentifier.isCelex("1201994N/ACT")).isTrue();
  }

  @Test
  void numbersAnActAsTheOfficialJournalCitesIt() {
    assertThat(citations.number(new ActIdentifier("32015R1998"), "")).hasValue("2015/1998");
    assertThat(citations.number(new ActIdentifier("32019R0103"), "")).hasValue("2019/103");
    assertThat(citations.number(new ActIdentifier("32010R0185"), "")).hasValue("185/2010");
    assertThat(citations.number(new ActIdentifier("32008L0050"), "")).hasValue("2008/50");
    assertThat(citations.number(new ActIdentifier("32015R1998R(01)"), "")).isEmpty();
    assertThat(citations.number(new ActIdentifier("12003T/ACT"), "")).isEmpty();
  }

  @Test
  void numbersAndCitesOtherNumberedActsWithTheYearFirst() {
    var frameworkDecision = new ActIdentifier("32002F0584");
    assertThat(citations.number(frameworkDecision, "")).hasValue("2002/584");
    assertThat(citations.cited(frameworkDecision)).isEqualTo("2002/584");
    assertThat(citations.written(frameworkDecision, "")).isEmpty();
  }

  @Test
  void givesTheYearTheTypeAndTheNumberOfANumberedAct() {
    assertThat(new ActIdentifier("31998R2531").numbered())
        .hasValue(new ActIdentifier.Numbered(1998, 'R', 2531));
    assertThat(new ActIdentifier("32019R0103").numbered())
        .hasValue(new ActIdentifier.Numbered(2019, 'R', 103));
    assertThat(new ActIdentifier("32015R1998R(01)").numbered()).isEmpty();
    assertThat(new ActIdentifier("12003T/ACT").numbered()).isEmpty();
  }

  @Test
  void coversRegulationsDirectivesAndDecisions() {
    assertThat(new ActIdentifier("32015R1998").covered()).isTrue();
    assertThat(new ActIdentifier("31995L0046").covered()).isTrue();
    assertThat(new ActIdentifier("32022D0728(01)").covered()).isTrue();
    assertThat(new ActIdentifier("62014CJ0362").covered()).as("a judgment").isFalse();
    assertThat(new ActIdentifier("52020PC0825").covered()).as("a proposal").isFalse();
    assertThat(new ActIdentifier("22021A0430(01)").covered()).as("an agreement").isFalse();
  }

  @Test
  void isCitedByItsNumberAndACorrigendumByTheActsToo() {
    assertThat(citations.cited(new ActIdentifier("32017R0815"))).isEqualTo("2017/815");
    assertThat(citations.cited(new ActIdentifier("31998R2531"))).isEqualTo("2531/98");
    assertThat(citations.cited(new ActIdentifier("32019R0103R(01)")))
        .isEqualTo("Corrigendum 1 to 2019/103");
    assertThat(citations.cited(new ActIdentifier("12003T/ACT"))).isEqualTo("12003T/ACT");
    assertThat(new ActIdentifier("32019R0103R(01)").corrigendum()).isTrue();
    assertThat(new ActIdentifier("32019R0103").corrigendum()).isFalse();
  }

  @Test
  void refusesWhatCantBeOne() {
    assertThat(ActIdentifier.isCelex("")).isFalse();
    assertThat(ActIdentifier.isCelex("32015R1998 x")).isFalse();
    assertThat(ActIdentifier.isCelex("02015R1998-20260322")).isFalse();
  }
}
