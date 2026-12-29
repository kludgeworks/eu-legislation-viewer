// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixturesConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Tests that what the page of an act asks of the histories agrees with the history of the act over
 * time, on the recorded answers of Cellar for 2015/1998 and the converter's fixtures of its texts.
 * The rules themselves are proved in their features.
 */
@Kind.ModuleIT(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import({RecordedCellar.class, FormexFixturesConfiguration.class})
class HistoryServiceModuleIT {
  private static final ActIdentifier AVSEC = new ActIdentifier("32015R1998");
  private static final ActIdentifier FEBRUARY_2026 = new ActIdentifier("32026R0449");
  private static final ActIdentifier EVENT = new ActIdentifier("32019R0413");
  private static final ActIdentifier JANUARY_2019 = new ActIdentifier("32019R0103");
  private static final ProvisionId POINT_C = new ProvisionId.Occurrence("anx/pnt_8.1.2.3/pnt_c");
  private static final LocalDate MARCH = LocalDate.parse("2026-03-22");
  private static final LocalDate OCTOBER = LocalDate.parse("2026-10-01");

  @Autowired Acts acts;
  @Autowired Texts texts;
  @Autowired Histories histories;

  @Test
  void givesTheAmendingActsTheCorrigendaAndWhenEachActAppliesAsTheHistoryHasThem() {
    var act = act();
    var overTime = histories.overTime(act, Language.ENG);
    var amending = histories.amendingActs(act, Language.ENG);

    assertThat(amending)
        .contains(FEBRUARY_2026, JANUARY_2019)
        .containsExactlyElementsOf(
            overTime.amendingActs().stream().map(ActOverTime.Amending::act).toList());
    assertThat(histories.corrigenda(act, act.id(), Language.ENG))
        .containsExactlyElementsOf(
            overTime.corrigenda().stream().map(History.Corrigendum::act).toList());
    // Its corrigendum has a title only in German.
    assertThat(histories.corrigenda(act, JANUARY_2019, Language.ENG)).isEmpty();
    assertThat(histories.corrigenda(act, JANUARY_2019, Language.DEU))
        .containsExactly(new ActIdentifier("32019R0103R(01)"));
    assertThat(histories.applying(act, act.id(), Set.of()))
        .isPresent()
        .isEqualTo(overTime.applying(act.id()));
    amending.forEach(each ->
        assertThat(histories.applying(act, each, Set.of())).isEqualTo(overTime.applying(each)));
    assertThat(histories.applying(act, FEBRUARY_2026, Set.of(OCTOBER)))
        .hasValueSatisfying(applying ->
            assertThat(applying)
                .isInstanceOfSatisfying(
                    Applying.From.class, from -> assertThat(from.day()).isEqualTo(OCTOBER)));
  }

  @Test
  void givesTheDayFromWhichEachWholeActApplies() {
    var act = act();

    var february = histories.wholeActDates(act, FEBRUARY_2026);
    assertThat(february.from()).isEqualTo(MARCH);
    assertThat(february.clauses())
        .singleElement()
        .satisfies(date -> {
          assertThat(date.kind()).isEqualTo(ActDate.Kind.ENTRY_INTO_FORCE);
          assertThat(date.clause().provisions())
              .extracting(ActDate.Provision::cited)
              .containsExactly("Article 2");
        });
    var event = histories.wholeActDates(act, EVENT);
    assertThat(event.from()).isNull();
    assertThat(event.clauses())
        .flatExtracting(date -> date.clause().provisions())
        .extracting(ActDate.Provision::cited)
        .containsExactly("Article 3");
  }

  @Test
  void givesTheTextAfterEachActAndTheHistoryOfAProvision() {
    var act = act();
    var built = built(act);
    var versions = act.timeline().versions();
    var reading = versions.reversed().stream().filter(built::containsKey).findFirst().orElseThrow();
    var included = histories.inclusions(act, Language.ENG, built);

    assertThat(included.through(reading))
        .isNotEmpty()
        .allSatisfy(each ->
            assertThat(histories.firstText(each, included, versions))
                .hasValueSatisfying(
                    start -> assertThat(included.includes(start.first(), each)).isTrue()));
    assertThat(histories.firstText(FEBRUARY_2026, included, versions))
        .hasValueSatisfying(start -> {
          assertThat(start.first().date()).isEqualTo(MARCH);
          assertThat(included.includes(Objects.requireNonNull(start.earlier()), FEBRUARY_2026))
              .isFalse();
        });
    assertThat(histories.lastAmendingAct(act, Language.ENG, built)).isEqualTo(FEBRUARY_2026);
    assertThat(histories.textAfter(act, act.id(), included))
        .hasValueSatisfying(start -> {
          assertThat(start.first().kind()).isEqualTo(Version.Kind.ORIGINAL);
          assertThat(start.earlier()).isNull();
        });

    var history = histories.provisionHistory(act, Language.ENG, reading, POINT_C, built);
    assertThat(history.provision()).isEqualTo(POINT_C);
    assertThat(history.acts()).isNotEmpty();
    assertThat(history.changes()).anyMatch(change -> change.act().equals(FEBRUARY_2026));
    assertThat(histories.applying(act, FEBRUARY_2026, history))
        .isEqualTo(histories.applying(act, FEBRUARY_2026, Set.of(OCTOBER)))
        .hasValueSatisfying(applying ->
            assertThat(applying)
                .isInstanceOfSatisfying(
                    Applying.From.class, from -> assertThat(from.day()).isEqualTo(OCTOBER)));
  }

  private Map<Version, TextTags> built(Act act) {
    return texts.tags(
        await()
            .atMost(Duration.ofMinutes(2))
            .until(() -> texts.prepare(act, Language.ENG), Preparation::settled));
  }

  private Act act() {
    return acts.find(AVSEC).orElseThrow();
  }
}
