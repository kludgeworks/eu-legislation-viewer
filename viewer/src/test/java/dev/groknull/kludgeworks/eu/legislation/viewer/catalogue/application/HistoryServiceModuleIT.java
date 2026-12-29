// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixturesConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.time.Duration;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Tests that what the page of an act asks of the histories agrees with the history of the act over
 * time. The rules themselves are proved in their features.
 */
@Kind.ModuleIT(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import({OneActCellar.class, FormexFixturesConfiguration.class})
class HistoryServiceModuleIT {
  @Autowired Acts acts;
  @Autowired Texts texts;
  @Autowired Histories histories;

  @Test
  void givesTheAmendingActsTheCorrigendaAndWhenEachActAppliesAsTheHistoryHasThem() {
    var act = act();
    var overTime = histories.overTime(act, Language.ENG);
    var amending = histories.amendingActs(act, Language.ENG);

    assertThat(amending)
        .isNotEmpty()
        .containsExactlyElementsOf(
            overTime.amendingActs().stream().map(ActOverTime.Amending::act).toList());
    assertThat(histories.corrigenda(act, act.id(), Language.ENG))
        .containsExactlyElementsOf(
            overTime.corrigenda().stream().map(History.Corrigendum::act).toList());
    assertThat(histories.applying(act, act.id(), Set.of()))
        .isPresent()
        .isEqualTo(overTime.applying(act.id()));
    amending.forEach(each ->
        assertThat(histories.applying(act, each, Set.of())).isEqualTo(overTime.applying(each)));
  }

  @Test
  void givesTheFirstTextOfEachIncludedActAndTheHistoryOfAProvision() {
    var act = act();
    var built =
        texts.tags(
            await()
                .atMost(Duration.ofMinutes(2))
                .until(() -> texts.prepare(act, Language.ENG), Preparation::settled));
    var versions = act.timeline().versions();
    var reading = versions.reversed().stream().filter(built::containsKey).findFirst().orElseThrow();
    var included = histories.inclusions(act, Language.ENG, built);

    assertThat(included.through(reading))
        .isNotEmpty()
        .allSatisfy(each ->
            assertThat(histories.firstText(each, included, versions))
                .hasValueSatisfying(
                    start -> assertThat(included.includes(start.first(), each)).isTrue()));
    var title = new ProvisionId.Title();
    assertThat(histories.provisionHistory(act, Language.ENG, reading, title, built).provision())
        .isEqualTo(title);
  }

  private Act act() {
    return acts.find(OneActCellar.CELEX).orElseThrow();
  }
}
