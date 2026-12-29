// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.ConversionRequested;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Failure;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.TextConverted;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixturesConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Tests the texts of versions through the module's API. The tests prepare a whole act. The ingest
 * module builds its versions in the background on the converter's fixtures, {@code FormexFixtures}.
 *
 * <p>The texts are kept as the events say, in any order the events arrive. When a version and the
 * one before it are both built, the module publishes {@link ConsecutiveTextsBuilt}.
 */
@Kind.ModuleIT(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import({OneActCellar.class, FormexFixturesConfiguration.class, TextsModuleIT.Heard.class})
class TextsModuleIT {
  @Autowired Acts acts;
  @Autowired Texts texts;
  @Autowired Content content;
  @Autowired JdbcClient jdbc;
  @Autowired ApplicationEventPublisher events;
  @Autowired TransactionTemplate transaction;
  @Autowired Heard heard;

  @Test
  void preparesEveryVersionOfAnActInTheLanguageAtOnceAndKeepsThem() {
    var act = act();
    var timeline = act.timeline();
    var version = consolidation();

    var preparing = texts.prepare(act, Language.ENG);
    assertThat(preparing.size()).isEqualTo(5);
    assertThat(preparing.settled()).isFalse();
    assertThat(Objects.requireNonNull(preparing.texts().get(version)).settled()).isFalse();

    // The texts are kept from the events of ingest alone.
    var prepared =
        await()
            .atMost(Duration.ofMinutes(2))
            .until(() -> texts.preparation(act, Language.ENG), Preparation::settled);
    // The two versions in the fixtures are built, with any that other tests kept. The fixtures
    // give no Formex file of the original, which Cellar lists: Cellar did not answer.
    assertThat(
            prepared.texts().entrySet().stream()
                .filter(entry -> entry.getValue() instanceof Text.Ready)
                .map(entry -> entry.getKey().celex()))
        .contains("02015R1998-20260322", "02015R1998-20261001");
    assertThat(prepared.texts().get(timeline.first()))
        .isInstanceOfSatisfying(
            Text.Failed.class,
            failed -> assertThat(failed.failure()).isEqualTo(Failure.UNAVAILABLE));
    var text = ((Text.Ready) Objects.requireNonNull(prepared.texts().get(version))).text();
    assertThat(content.read(text)).isPresent();
    await().until(() -> kept(version.celex()), kept -> kept == 1);
    // The preparation settles once. It records what was done to each version as it happened.
    assertThat(prepared.took()).isPresent();
    assertThat(prepared.entries())
        .filteredOn(step -> step.celex().equals(version.celex()))
        .extracting(Preparation.Entry::kind)
        .containsExactly(Preparation.Entry.Kind.STARTED, Preparation.Entry.Kind.BUILT);
    assertThat(
            prepared.entries().stream()
                .filter(step -> step.kind() == Preparation.Entry.Kind.BUILT)
                .map(Preparation.Entry::took))
        .allSatisfy(took -> assertThat(took).isNotNull());
  }

  /** Cellar lists Formex of 2015/1998 in English and French only. */
  @Test
  void asksForNoTextInALanguageThatCellarDoesNotList() {
    var preparing = texts.prepare(act(), Language.DEU);

    assertThat(preparing.size()).isZero();
    assertThat(heard.requested).noneMatch(requested -> requested.language() == Language.DEU);
  }

  @Test
  void saysThatAVersionAndTheOneBeforeAreBuiltOnceBothAreBuilt() {
    var versions = timeline().versions();
    var earlier = versions.get(1);
    var later = versions.get(2);
    // Any two texts can stand in for the texts of the versions.
    var before =
        content.store(
            earlier.celex(),
            Language.ENG,
            "test",
            LegalTexts.sample("06.02.1/02015R1998-20260101.xml"));
    var after =
        content.store(
            later.celex(),
            Language.ENG,
            "test",
            LegalTexts.sample("06.02.1/02015R1998-20260322.xml"));

    // The later text is built first. It is kept with no text before it. The event comes when the
    // earlier text is kept.
    built(later);
    await().until(() -> kept(later.celex()), kept -> kept == 1);
    built(earlier);

    await()
        .atMost(Duration.ofMinutes(1))
        .until(
            () -> heard.consecutive, all -> all.contains(new ConsecutiveTextsBuilt(before, after)));
  }

  @Test
  void saysWhyATextCouldntBeBuilt() {
    var prepared =
        await()
            .atMost(Duration.ofMinutes(1))
            .until(() -> texts.prepare(act(), Language.FRA), Preparation::settled);

    assertThat(prepared.texts().get(consolidation()))
        .isInstanceOfSatisfying(
            Text.Failed.class,
            failed -> assertThat(failed.failure()).isEqualTo(Failure.OUT_OF_SCOPE));
  }

  @Test
  void triesAnActAgainWhereThatMayHelpAndPreparesItOver() {
    var act = act();
    var celex = consolidation().celex();
    await()
        .atMost(Duration.ofMinutes(1))
        .until(() -> texts.prepare(act, Language.FRA), Preparation::settled);
    // This makes it look as if the Publications Office did not answer for the version on any
    // attempt.
    jdbc.sql(
            "update ingest_job set failure = 'UNAVAILABLE' where celex = ? and language_code ="
                + " 'FRA'")
        .param(celex)
        .update();
    jdbc.sql(
            "update text_progress set failure = 'UNAVAILABLE' where celex = ? and language_code ="
                + " 'FRA'")
        .param(celex)
        .update();

    texts.retry(act, Language.FRA);

    // The act is prepared again. Only the failed version is tried again. It fails as the fixtures
    // do in French.
    var prepared =
        await()
            .atMost(Duration.ofMinutes(1))
            .until(
                () -> texts.preparation(act, Language.FRA),
                preparation ->
                    preparation.settledAt() != null
                        && preparation.entries().stream()
                            .anyMatch(step -> step.kind() == Preparation.Entry.Kind.FAILED));
    // The steps are either "started, then failed" or only "failed". The events arrive in any
    // order, and a text that failed does not start after that.
    assertThat(prepared.entries())
        .allSatisfy(step -> assertThat(step.celex()).isEqualTo(celex))
        .extracting(Preparation.Entry::kind)
        .isIn(
            List.of(Preparation.Entry.Kind.STARTED, Preparation.Entry.Kind.FAILED),
            List.of(Preparation.Entry.Kind.FAILED));
    assertThat(prepared.texts().get(consolidation()))
        .isInstanceOfSatisfying(
            Text.Failed.class,
            failed -> assertThat(failed.failure()).isEqualTo(Failure.OUT_OF_SCOPE));
  }

  private Act act() {
    return acts.find(OneActCellar.CELEX).orElseThrow();
  }

  private Timeline timeline() {
    return act().timeline();
  }

  private Version consolidation() {
    return timeline().startingOn(LocalDate.of(2026, 3, 22)).orElseThrow();
  }

  private void built(Version version) {
    transaction.executeWithoutResult(
        status -> events.publishEvent(new TextConverted(version.celex(), Language.ENG)));
  }

  /** How many texts in English of {@code celex} are kept as built. */
  private long kept(String celex) {
    return jdbc.sql(
            "select count(*) from text_progress where celex = ? and language_code = 'ENG' and"
                + " progress = 'BUILT'")
        .param(celex)
        .query(Long.class)
        .single();
  }

  /** Keeps each {@link ConsecutiveTextsBuilt} and {@link ConversionRequested} that it publishes. */
  @TestConfiguration(proxyBeanMethods = false)
  static class Heard {
    final List<ConsecutiveTextsBuilt> consecutive = new CopyOnWriteArrayList<>();
    final List<ConversionRequested> requested = new CopyOnWriteArrayList<>();

    @EventListener
    void on(ConversionRequested event) {
      requested.add(event);
    }

    @EventListener
    void on(ConsecutiveTextsBuilt event) {
      consecutive.add(event);
    }
  }
}
