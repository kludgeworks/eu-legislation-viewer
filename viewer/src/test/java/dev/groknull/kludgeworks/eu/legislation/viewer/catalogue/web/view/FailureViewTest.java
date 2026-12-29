// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ReadComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.FailureView.Action;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Failure;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests how the page of the version of 31 December 2021 of 2015/1998 says why the version could not
 * be made. For each kind of failure, {@link FailureView} gives its words and only the actions that
 * can help. The versions are Cellar's, recorded.
 */
class FailureViewTest {
  static final Act AVSEC = RecordedActs.act(new ActIdentifier("32015R1998"));
  static final String PAGES = "/eli/reg_impl/2015/1998/";
  static final String SELF = PAGES + "2021-12-31/eng";
  static final Version VERSION = version("02015R1998-20211231");
  static final String TRACE = "4bf92f3577b34da6a3ce929d0e0e4736";
  static final LocalDate TODAY = LocalDate.of(2026, 6, 1);
  static final InTheLanguage ENGLISH = ReadFixtures.inTheLanguage(AVSEC, Language.ENG, TODAY);
  static final InTheLanguage IRISH = ReadFixtures.inTheLanguage(AVSEC, Language.GLE, TODAY);

  static Stream<Arguments> agreements() {
    return Stream.of(
        arguments(
            "22026A00184",
            LocalDate.of(2026, 4, 1),
            "22026A00184 was not yet in force on 1 April 2026",
            "Its date of adoption is 17 January 2026. It applies provisionally from 1 May 2026. Its"
                + " entry into force is not known.",
            "Read it from 1 May 2026"),
        arguments(
            "22021A0430(01)",
            LocalDate.of(2020, 12, 31),
            "22021A0430(01) was not yet in force on 31 December 2020",
            "Its date of adoption is 30 December 2020. It applied provisionally from 1 January"
                + " 2021. It entered into force on 1 May 2021.",
            "Read it from 1 January 2021"));
  }

  @ParameterizedTest
  @MethodSource("agreements")
  void saysWhenAnAgreementAppliesProvisionallyNotThatItCameIntoForce(
      String celex, LocalDate asked, String heading, String words, String action) {
    var agreement = RecordedActs.act(new ActIdentifier(celex));

    var before =
        FailureView.before(
            agreement,
            asked,
            LocalDate.of(2026, 12, 4),
            Language.ENG,
            ReadFixtures.dates(agreement, null, asked),
            Citing.plain().apply(agreement.id()));

    assertThat(said(before.heading())).isEqualTo(heading);
    assertThat(said(before.words())).isEqualTo(words);
    assertThat(before.actions()).extracting(each -> said(each.label())).first().isEqualTo(action);
  }

  @Test
  void saysThatTheActWasNotInTheLawBeforeItsFirstTextAndOffersThatText() {
    var asked = LocalDate.of(2000, 1, 1);
    var dates = ReadFixtures.dates(AVSEC, null, asked);
    var reading = panel(FailureView.before(AVSEC, asked, TODAY, Language.ENG, dates, "2015/1998"));
    var comparing =
        panel(
            FailureView.comparingBefore(
                AVSEC, asked, LocalDate.of(2026, 10, 1), TODAY, Language.ENG, dates, "2015/1998"));

    assertThat(reading.select("#failure").text())
        .isEqualTo("2015/1998 was not in the law on 1 January 2000");
    assertThat(reading.select(".choices a").eachText())
        .containsExactly(
            "Read it as it first came into force",
            "The act in the Official Journal ↗ (opens EUR-Lex)");
    assertThat(comparing.select("#failure").text())
        .isEqualTo("2015/1998 was not in the law on 1 January 2000");
    assertThat(comparing.select(".choices a.button").eachText())
        .containsExactly("Compare from 15 November 2015");
  }

  @Test
  void offersToTryAgainWhenTheTextDidNotComeFromThePublicationsOffice() {
    var failure =
        FailureView.reading(
            AVSEC,
            VERSION,
            new Text.Failed(Failure.UNAVAILABLE, TRACE),
            Language.ENG,
            SELF,
            ENGLISH,
            Citing.plain());

    assertThat(said(failure.heading()))
        .isEqualTo("We did not get this text from the Publications Office");
    assertThat(failure.fault()).isTrue();
    assertThat(failure.retry()).isEqualTo(SELF);
    assertThat(failure.actions())
        .extracting(action -> said(action.label()), Action::href, Action::button)
        .containsExactly(
            tuple("Read the text before (from 1 July 2021)", PAGES + "2021-07-01/eng", true),
            tuple("Read the text after (from 1 March 2022)", PAGES + "2022-03-01/eng", true),
            tuple(
                "Read this text on EUR-Lex",
                "https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:02015R1998-20211231",
                false));
    assertThat(failure.reference()).isNull();
  }

  @Test
  void offersNoTryAgainWhereItCantHelpButAReferenceWhereAReportCan() {
    var unsupported =
        FailureView.reading(
            AVSEC,
            VERSION,
            new Text.Failed(Failure.UNSUPPORTED, TRACE),
            Language.ENG,
            SELF,
            ENGLISH,
            Citing.plain());
    var error =
        FailureView.reading(
            AVSEC,
            VERSION,
            new Text.Failed(Failure.ERROR, TRACE),
            Language.ENG,
            SELF,
            ENGLISH,
            Citing.plain());

    assertThat(unsupported.retry()).isNull();
    assertThat(unsupported.reference()).isEqualTo("02015R1998-20211231 · eng · " + TRACE);
    assertThat(error.retry()).isEqualTo(SELF);
    assertThat(error.reference()).isEqualTo("02015R1998-20211231 · eng · " + TRACE);
  }

  @Test
  void pointsToTheLanguagesAVersionIsInWhenItHasNoFormexInThisOne() {
    var failure =
        FailureView.reading(
            AVSEC,
            VERSION,
            new Text.Failed(Failure.NO_FORMEX, TRACE),
            Language.GLE,
            PAGES + "2021-12-31/gle",
            IRISH,
            Citing.plain());

    assertThat(said(failure.heading())).isEqualTo("Not available in Irish");
    assertThat(failure.fault()).isFalse();
    assertThat(failure.retry()).isNull();
    assertThat(failure.facts()).extracting(fact -> said(fact.term())).contains("Is in");
    assertThat(failure.actions().getFirst())
        .extracting(action -> said(action.label()), Action::href, Action::button)
        .containsExactly("Read it in English", PAGES + "2021-12-31/eng", true);
  }

  @Test
  void quotesTheFailedAttemptsTraceIdSoAReportFindsItsLogLines() {
    var traced =
        FailureView.reading(
            AVSEC,
            VERSION,
            new Text.Failed(Failure.ERROR, TRACE),
            Language.ENG,
            SELF,
            ENGLISH,
            Citing.plain());
    var untraced =
        FailureView.reading(
            AVSEC,
            VERSION,
            new Text.Failed(Failure.ERROR, null),
            Language.ENG,
            SELF,
            ENGLISH,
            Citing.plain());

    assertThat(traced.reference()).isEqualTo("02015R1998-20211231 · eng · " + TRACE);
    assertThat(untraced.reference()).isEqualTo("02015R1998-20211231 · eng");
  }

  @Test
  void saysAVersionTheLanguageHasNoTextOfIsNotAvailableInItByName() {
    var failure =
        FailureView.missing(
            AVSEC, VERSION, Language.GLE, PAGES + "2021-12-31/gle", IRISH, Citing.plain());

    assertThat(said(failure.heading())).isEqualTo("Not available in Irish");
    assertThat(failure.fault()).isFalse();
    assertThat(failure.reference()).isNull();
    assertThat(failure.facts())
        .filteredOn(fact -> said(fact.term()).equals("Is in"))
        .extracting(fact -> said(fact.detail()))
        .allMatch(detail -> detail.contains("English") && !detail.contains("ENG"));
    assertThat(failure.actions().getFirst())
        .extracting(action -> said(action.label()), Action::href, Action::button)
        .containsExactly("Read it in English", PAGES + "2021-12-31/eng", true);
  }

  @Test
  void offersTheComparisonOfTheVersionsEitherSideFirst() {
    var from = version("02015R1998-20210701");

    var failure =
        FailureView.comparing(
            AVSEC,
            from,
            VERSION,
            VERSION,
            new Text.Failed(Failure.UNAVAILABLE, TRACE),
            Language.ENG,
            PAGES + "eng/compare?from=2021-07-01&to=2021-12-31",
            ENGLISH,
            Citing.plain());

    assertThat(failure.actions().getFirst())
        .extracting(action -> said(action.label()), Action::href, Action::button)
        .containsExactly(
            "Compare the text before it with the text after it",
            PAGES + "eng/compare?from=2021-07-01&to=2022-03-01",
            true);
  }

  @Test
  void saysTheActCouldntBePreparedWithItsFirstFailure() {
    var texts = new LinkedHashMap<Version, Text>();
    texts.put(version("02015R1998-20210701"), new Text.Failed(Failure.NO_FORMEX, TRACE));
    texts.put(VERSION, new Text.Failed(Failure.UNAVAILABLE, TRACE));
    var preparation =
        new Preparation(
            AVSEC.id(), Language.ENG, Instant.EPOCH, Instant.EPOCH, texts, List.of(), 0);

    var failure =
        FailureView.act(
            AVSEC,
            preparation,
            SELF,
            new Frame.Results("aviation security", "/?q=aviation%20security"));

    assertThat(said(failure.heading())).isEqualTo("The preparation of this act failed");
    assertThat(said(failure.words()))
        .isEqualTo(
            "The conversion of each of its 2 texts failed. The first failure: the Publications"
                + " Office has no Formex of it in this language.");
    // One of them can answer now, so a retry can help.
    assertThat(failure.retry()).isEqualTo(SELF);
    assertThat(failure.actions())
        .extracting(action -> said(action.label()), Action::href)
        .containsExactly(
            tuple(
                "Read it on EUR-Lex",
                "https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:32015R1998"),
            tuple("Go to the results for “aviation security”", "/?q=aviation%20security"));
  }

  @Test
  void hasNoWayBackToResultsWithoutASearch() {
    var texts = new LinkedHashMap<Version, Text>();
    texts.put(VERSION, new Text.Failed(Failure.UNAVAILABLE, TRACE));
    var preparation =
        new Preparation(
            AVSEC.id(), Language.ENG, Instant.EPOCH, Instant.EPOCH, texts, List.of(), 0);

    assertThat(FailureView.act(AVSEC, preparation, SELF, null).actions())
        .extracting(action -> said(action.label()))
        .containsExactly("Read it on EUR-Lex");
  }

  private static Version version(String celex) {
    return AVSEC.timeline().versions().stream()
        .filter(v -> v.celex().equals(celex))
        .findFirst()
        .orElseThrow();
  }

  private static Document panel(FailureView failure) {
    return Jsoup.parse(ReadComponents.failurePanel(Words.in(Locale.UK), failure));
  }

  /** Returns {@code message} as the English bundle says it. */
  private static String said(Message message) {
    return Words.in(Locale.UK).text(message);
  }
}
