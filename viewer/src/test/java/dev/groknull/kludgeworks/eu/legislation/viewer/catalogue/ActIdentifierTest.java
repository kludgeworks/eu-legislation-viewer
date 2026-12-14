// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Tests CELEX numbers as Cellar has them. The rules come from the EUR-Lex page "How CELEX numbers
 * are composed".
 */
class ActIdentifierTest {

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
    assertThat(new ActIdentifier("32015R1998").number()).contains("2015/1998");
    assertThat(new ActIdentifier("32019R0103").number()).contains("2019/103");
    assertThat(new ActIdentifier("32010R0185").number()).contains("185/2010");
    assertThat(new ActIdentifier("32008L0050").number()).contains("2008/50");
    assertThat(new ActIdentifier("32015R1998R(01)").number()).isEmpty();
    assertThat(new ActIdentifier("12003T/ACT").number()).isEmpty();
  }

  @Test
  void numbersAndCitesOtherNumberedActsWithTheYearFirst() {
    var frameworkDecision = new ActIdentifier("32002F0584");
    assertThat(frameworkDecision.number()).contains("2002/584");
    assertThat(frameworkDecision.cited()).isEqualTo("2002/584");
    assertThat(Search.theNumberAsWritten(frameworkDecision, "")).isEmpty();
  }

  @Test
  void givesTheYearTheTypeAndTheNumberOfANumberedAct() {
    assertThat(new ActIdentifier("31998R2531").numbered())
        .contains(new ActIdentifier.Numbered(1998, 'R', 2531));
    assertThat(new ActIdentifier("32019R0103").numbered())
        .contains(new ActIdentifier.Numbered(2019, 'R', 103));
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
    assertThat(new ActIdentifier("32017R0815").cited()).isEqualTo("2017/815");
    assertThat(new ActIdentifier("31998R2531").cited()).isEqualTo("2531/98");
    assertThat(new ActIdentifier("32019R0103R(01)").cited()).isEqualTo("Corrigendum 1 to 2019/103");
    assertThat(new ActIdentifier("12003T/ACT").cited()).isEqualTo("12003T/ACT");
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
