// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.PreparingView.Progress;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SequencedMap;
import org.junit.jupiter.api.Test;

/**
 * Tests what the preparing page says while the act waits behind the versions of other acts, and of
 * the versions of 2015/1998 that are worked on. The versions are Cellar's, recorded.
 */
class PreparingViewTest {
  static final Act AVSEC = RecordedActs.act(new ActIdentifier("32015R1998"));

  @Test
  void listsTheVersionsBeingConvertedAndThoseToBeTriedAgain() {
    var versions =
        CatalogueServices.get(TheVersions.class).in(AVSEC, Language.ENG).orElseThrow().versions();
    var texts = new LinkedHashMap<Version, Text>();
    versions.forEach(version -> texts.put(version, new Text.Ready(new TextId(1))));
    texts.put(versions.getFirst(), new Text.Converting(1));
    texts.put(versions.get(1), new Text.Waiting(2));
    texts.put(versions.get(2), new Text.Waiting(0));

    var progress = Progress.of(AVSEC, prepared(texts), Instant.EPOCH);

    assertThat(progress.waiting()).isNull();
    assertThat(progress.running()).hasSize(2);
    assertThat(said(progress.running().getFirst()))
        .startsWith("Text 1 of " + versions.size())
        .endsWith(" · converting");
    assertThat(said(progress.running().get(1)))
        .startsWith("Text 2 of " + versions.size())
        .endsWith(" · attempt 2 failed, and the viewer tries again");
  }

  @Test
  void saysTheActWaitsItsTurnOnlyWhileNothingOfItWasTried() {
    var versions =
        CatalogueServices.get(TheVersions.class).in(AVSEC, Language.ENG).orElseThrow().versions();
    var texts = new LinkedHashMap<Version, Text>();
    versions.forEach(version -> texts.put(version, new Text.Waiting(0)));

    assertThat(Progress.of(AVSEC, prepared(texts), Instant.EPOCH).waiting()).isNotNull();

    texts.put(versions.getFirst(), new Text.Waiting(1));

    assertThat(Progress.of(AVSEC, prepared(texts), Instant.EPOCH).waiting()).isNull();
  }

  private static Preparation prepared(SequencedMap<Version, Text> texts) {
    return new Preparation(AVSEC.id(), Language.ENG, Instant.EPOCH, null, texts, List.of(), 0);
  }

  @Test
  void countsTheDatesOfTheAmendedProvisions() {
    assertThat(said(Progress.dates(386))).isEqualTo("386 dates, one for each amended provision");
    assertThat(said(Progress.dates(1))).isEqualTo("1 date, for the one amended provision");
    assertThat(said(Progress.dates(0))).isEqualTo("None: no act amended its provisions");
  }

  @Test
  void saysPlainlyHowManyVersionsOfOtherActsAreAheadRoundingPastTen() {
    assertThat(said(Progress.waiting(43)))
        .isEqualTo(
            "About 40 texts of other acts are before this act. There is no error. This act starts"
                + " by itself.");
    assertThat(said(Progress.waiting(3))).startsWith("3 texts of other acts are before this act.");
    assertThat(said(Progress.waiting(1)))
        .startsWith("1 text of a different act is before this act.");
    assertThat(said(Progress.waiting(0)))
        .isEqualTo("There is no error. This act starts by itself.");
  }

  /** Returns {@code message} as the English bundle says it. */
  private static String said(Message message) {
    return Words.in(Locale.UK).text(message);
  }

  @Test
  void writesDateSourceNotesNextToEachKnownDate() {
    var clause =
        new ActDate.Clause(
            ActDate.Anchor.PUBLICATION,
            1,
            List.of(new ActDate.Provision(ActDate.Provision.Type.ARTICLE, "5")),
            List.of(),
            List.of(),
            "DATPUB +1 V ART 5");
    var dated =
        withDates(
            List.of(
                new ActDate(
                    LocalDate.of(2020, 7, 2),
                    ActDate.Kind.ENTRY_INTO_FORCE,
                    false,
                    false,
                    clause,
                    ActDate.Source.CLAUSE_AND_JOURNAL),
                new ActDate(
                    LocalDate.of(2020, 8, 1),
                    ActDate.Kind.APPLICATION,
                    false,
                    false,
                    clause,
                    ActDate.Source.TEXT),
                new ActDate(
                    LocalDate.of(2020, 9, 1),
                    ActDate.Kind.TAKING_EFFECT,
                    false,
                    false,
                    clause,
                    ActDate.Source.NOT_CONFIRMED)));
    var prep =
        new Preparation(
            dated.id(), Language.ENG, Instant.EPOCH, null, new LinkedHashMap<>(), List.of(), 0);

    var view =
        PreparingView.reading(
            dated, prep, LocalDate.of(2020, 7, 2), "/self", Instant.EPOCH, Citing.plain());

    assertThat(view.known().stream().flatMap(fact -> fact.details().stream()))
        .map(PreparingViewTest::said)
        .contains(
            "from 2 July 2020 (from the Official Journal), Article 5",
            "from 1 August 2020 (from the enacted text), Article 5",
            "from 1 September 2020 (the sources do not agree), Article 5");
  }

  @Test
  void writesADateOfProvisionalApplicationAlsoForAPart() {
    var clause =
        new ActDate.Clause(
            null,
            null,
            List.of(new ActDate.Provision(ActDate.Provision.Type.ARTICLE, "23.3.2")),
            List.of(),
            List.of(new ActIdentifier("22026X00868")),
            "V ART 23.3.2 ET 22026X00868");
    var dated =
        withDates(
            List.of(
                new ActDate(
                    LocalDate.of(2026, 5, 1),
                    ActDate.Kind.APPLICATION,
                    false,
                    true,
                    clause,
                    ActDate.Source.CELLAR),
                new ActDate(
                    LocalDate.of(2026, 7, 1),
                    ActDate.Kind.APPLICATION,
                    true,
                    true,
                    clause,
                    ActDate.Source.CELLAR)));
    var prep =
        new Preparation(
            dated.id(), Language.ENG, Instant.EPOCH, null, new LinkedHashMap<>(), List.of(), 0);

    var view =
        PreparingView.reading(
            dated, prep, LocalDate.of(2026, 6, 1), "/self", Instant.EPOCH, Citing.plain());

    assertThat(view.known().stream().flatMap(fact -> fact.details().stream()))
        .map(PreparingViewTest::said)
        .contains(
            "provisionally from 1 May 2026, Article 23.3.2",
            "a part provisionally from 1 July 2026, Article 23.3.2");
  }

  /** Returns the act of AVSEC, with one original text and {@code dates} as its own dates. */
  private static Act withDates(List<ActDate> dates) {
    return new Act(
        AVSEC.id(),
        AVSEC.eli(),
        AVSEC.type(),
        AVSEC.titles(),
        AVSEC.dateOfDocument(),
        true,
        null,
        List.of(),
        new Timeline(
            List.of(
                new Version(
                    Version.Kind.ORIGINAL,
                    LocalDate.of(2020, 7, 2),
                    AVSEC.id().celex(),
                    false,
                    List.of(),
                    AVSEC.timeline().first().languages(),
                    AVSEC.timeline().first().formex()))),
        new ActDates(AVSEC.id(), dates, Map.of()),
        List.of(),
        AVSEC.publications());
  }
}
