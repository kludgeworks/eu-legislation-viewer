// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.ActChanged;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixturesConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.events.core.EventPublicationRegistry;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.annotation.DirtiesContext;

/**
 * Tests, through the module's API, that a held act that Cellar changed is read again, and that each
 * difference has its effect. The test prepares 2015/1998 in English on the converter's fixtures.
 * Then the scan's event, {@code ActChanged}, says that Cellar changed the act:
 *
 * <ol>
 *   <li>Cellar also lists the consolidation of 1 March 2022, as in {@link OneActCellar#REFRESHED}.
 *       It is prepared in each of its languages, English and French, on its own. The fixtures have
 *       no Formex of it, so each build fails. The kept counts of the act's steps are dropped, to be
 *       counted again.
 *   <li>Cellar no longer lists the consolidation of 22 March 2026. The first read records it as
 *       missing. A second read 30 minutes later withdraws it, and its text is deleted.
 *   <li>The original text starts one day earlier, as when a revision of a rule moves its start. The
 *       read stores the new start.
 * </ol>
 */
@Kind.ModuleIT(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import({OneActCellar.class, FormexFixturesConfiguration.class})
// TextsModuleIT has the same context and runs in the same JVM. It needs a store without these
// changes.
@DirtiesContext
class RefreshModuleIT {
  private static final String MARCH_2026 = "02015R1998-20260322";
  private static final Duration MINUTE = Duration.ofMinutes(1);

  @Autowired Acts acts;
  @Autowired Texts texts;
  @Autowired Content content;
  @Autowired OneActCellar cellar;
  @Autowired JdbcClient jdbc;
  @Autowired EventPublicationRegistry publications;

  @Test
  void readsAChangedActAgainAndActsOnEachDifference(Scenario scenario) {
    var act = acts.find(OneActCellar.CELEX).orElseThrow();
    await()
        .atMost(Duration.ofMinutes(2))
        .until(() -> texts.prepare(act, Language.ENG), preparation -> !preparation.preparing());
    assertThat(content.texts(List.of(MARCH_2026), Language.ENG)).containsKey(MARCH_2026);

    // Cellar lists one more version.
    cellar.answerWith(OneActCellar.REFRESHED);
    changed(scenario)
        .andWaitForStateChange(this::versions, versions -> versions.size() == 6)
        .andVerify(versions -> assertThat(versions).hasSize(6));
    var refreshed = acts.find(OneActCellar.CELEX).orElseThrow();
    var march = refreshed.timeline().startingOn(LocalDate.of(2022, 3, 1)).orElseThrow();
    // The new version is prepared in each of its languages, on its own.
    for (var language : List.of(Language.ENG, Language.FRA)) {
      var prepared =
          await()
              .atMost(MINUTE)
              .until(
                  () -> texts.preparation(refreshed, language),
                  preparation -> {
                    var text = preparation.texts().get(march);
                    return text != null && text.settled();
                  });
      // Built, and failed: the converter's fixtures have no Formex of it for the version.
      assertThat(prepared.texts().get(march)).isInstanceOf(Text.Failed.class);
    }

    // Cellar no longer lists the consolidation of 22 March 2026: one read records it missing.
    cellar.answerWith(
        OneActCellar.with(
            OneActCellar.REFRESHED.timeline().versions().stream()
                .filter(each -> !each.celex().equals(MARCH_2026))
                .toList()));
    changed(scenario)
        .andWaitForStateChange(() -> missing(MARCH_2026), Boolean::booleanValue)
        .andVerify(_ -> assertThat(versions()).hasSize(6));

    // A read 30 minutes later withdraws it, and its text goes.
    jdbc.sql(
            """
            update catalogued_act
            set missing = jsonb_build_object(cast(:version as text), now() - interval '31 minutes')
            where celex = :act\
            """)
        .param("version", MARCH_2026)
        .param("act", OneActCellar.CELEX.celex())
        .update();
    changed(scenario)
        .andWaitForStateChange(
            this::versions,
            versions -> versions.stream().noneMatch(each -> each.celex().equals(MARCH_2026)))
        .andVerify(_ ->
            await()
                .atMost(MINUTE)
                .until(() -> content.texts(List.of(MARCH_2026), Language.ENG).isEmpty()));

    // The original text starts one day earlier.
    var versions = versions();
    var original = versions.getFirst();
    var earlier = original.date().minusDays(1);
    cellar.answerWith(
        OneActCellar.with(
            Stream.concat(
                    Stream.of(
                        new Version(
                            original.kind(),
                            earlier,
                            original.celex(),
                            original.interim(),
                            original.integrates(),
                            original.languages(),
                            original.formex())),
                    versions.stream().skip(1))
                .toList()));
    changed(scenario)
        .andWaitForStateChange(() -> versions().getFirst(), first -> first.date().equals(earlier))
        .andVerify(first -> assertThat(first.date()).isEqualTo(earlier));
  }

  /**
   * Publishes what the scan publishes once Cellar changed the act, and the act is quiet. It waits
   * first for the work of the events before, so that the state that the test waits for is new.
   */
  private Scenario.When<Void> changed(Scenario scenario) {
    await().atMost(MINUTE).until(() -> publications.findIncompletePublications().isEmpty());
    return scenario.publish(new ActChanged(OneActCellar.CELEX)).andWaitAtMost(MINUTE);
  }

  private List<Version> versions() {
    return acts.find(OneActCellar.CELEX).orElseThrow().timeline().versions();
  }

  private boolean missing(String celex) {
    return jdbc.sql(
            """
            select missing ->> cast(:version as text) is not null from catalogued_act
            where celex = :act\
            """)
        .param("version", celex)
        .param("act", OneActCellar.CELEX.celex())
        .query(Boolean.class)
        .single();
  }
}
