// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ReadComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.jsoup.Jsoup;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests the Reading card of {@link ReadingCard}, as the English bundle says it for the versions of
 * 2015/1998. Today is 5 November 2026. The versions are Cellar's, recorded.
 */
class ReadingCardTest {
  private static final TheHistory HISTORY = CatalogueServices.get(TheHistory.class);
  private static final TheLawOfAnAct LAW = CatalogueServices.get(TheLawOfAnAct.class);

  static final Act AVSEC = RecordedActs.act(new ActIdentifier("32015R1998"));
  static final LocalDate TODAY = LocalDate.of(2026, 11, 5);

  @Test
  void readsTheLawOnTheDayAskedByItsVersionAndTheActsThatMadeIt() {
    var card = card("2021-12-31", "2022-02-14", TODAY);
    assertThat(title(card)).isEqualTo("2015/1998 · the law on 14 Feb 2022");
    assertThat(card.day()).isEqualTo(LocalDate.parse("2022-02-14"));
    assertThat(version(card))
        .isEqualTo("From the text of 31 December 2021 · applied until 28 February 2022");
    assertThat(card.celex()).isEqualTo("02015R1998-20211231");
    assertThat(card.eurLex())
        .isEqualTo("https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:02015R1998-20211231");
    // Corrigendum 1 to 2019/103 corrects the German text only, so the English card leaves it out.
    assertThat(made(card)).isEqualTo("made by 2019/103, 2019/1583, 2020/910");
    assertThat(
            made(
                ReadingCard.of(
                    HISTORY.of(AVSEC, Language.DEU),
                    version("2021-12-31"),
                    LocalDate.parse("2021-12-31"),
                    TODAY,
                    List.of(),
                    LAW.on(LAW.of(AVSEC, Language.DEU, Map.of()), LocalDate.parse("2021-12-31")),
                    ReadFixtures.inTheLanguage(AVSEC, Language.DEU, TODAY),
                    ReadFixtures.dates(AVSEC, version("2021-12-31"), LocalDate.parse("2021-12-31")),
                    Citing.cite(AVSEC),
                    Citing.plain())))
        .isEqualTo("made by 2019/103, 2019/1583, 2020/910 · also 1 corrigendum");
    assertThat(card.published())
        .startsWith(
            "2019/103: Commission Implementing Regulation (EU) 2019/103 of 23 January 2019 amending"
                + " Implementing Regulation (EU) 2015/1998")
        // The hover names the same acts as the line: not the German corrigendum.
        .contains(" · OJ L 21, 24.1.2019\n2019/1583: ")
        .endsWith("(Text with EEA relevance) · OJ L 208, 1.7.2020");
    assertThat(card.status().size()).isZero();
    assertThat(card.picker().single()).isEqualTo("/eli/reg_impl/2015/1998/eng");
    assertThat(card.picker().range()).isEqualTo("/eli/reg_impl/2015/1998/eng/compare");
    assertThat(card.picker().on()).isEqualTo("2022-02-14");
    assertThat(card.picker().from()).isNull();
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "2026-10-01 | 2026-10-01 | 2026-11-05 | A new text starts on this day · current text",
        "2026-03-22 | 2026-04-02 | 2026-05-01 | From the text of 22 March 2026 · applies until 30"
            + " September 2026 · current text",
        "2026-10-01 | 2026-10-01 | 2026-05-01 | A new text starts on this day · next text"
      })
  void callsTheTextThatAppliesTodayCurrentAndTheOneAfterItNext(
      String version, String asked, LocalDate today, String line) {
    assertThat(version(card(version, asked, today))).isEqualTo(line);
  }

  @Test
  void saysWhatMadeEachKindOfVersion() {
    assertThat(made(card("2015-11-15", "2015-11-15", TODAY)))
        .isEqualTo("the act as published · OJ L 299, 14.11.2015");
    assertThat(made(card("2016-02-29", "2016-02-29", TODAY))).isEqualTo("made by 2015/2426");
    assertThat(made(card("2018-02-06", "2018-02-06", TODAY))).isEqualTo("made by 2018/55");
  }

  @Test
  void namesOnlyTheActsThatChangeThePagesLanguage() {
    // 2022/463 changes only the German text of 2015/1998. Its version of 12 April 2022 has the same
    // English wording as the text before.
    var april = version("2022-04-12");
    var english =
        ReadingCard.of(
            HISTORY.of(AVSEC, Language.ENG),
            april,
            april.date(),
            TODAY,
            List.of(),
            LAW.on(LAW.of(AVSEC, Language.ENG, Map.of()), april.date()),
            ReadFixtures.inTheLanguage(AVSEC, Language.ENG, TODAY),
            ReadFixtures.dates(AVSEC, april, april.date()),
            Citing.cite(AVSEC),
            Citing.plain());
    var german =
        ReadingCard.of(
            HISTORY.of(AVSEC, Language.DEU),
            april,
            april.date(),
            TODAY,
            List.of(),
            LAW.on(LAW.of(AVSEC, Language.DEU, Map.of()), april.date()),
            ReadFixtures.inTheLanguage(AVSEC, Language.DEU, TODAY),
            ReadFixtures.dates(AVSEC, april, april.date()),
            Citing.cite(AVSEC),
            Citing.plain());

    assertThat(made(english)).isEqualTo("Same wording in English as the text of 4 April 2022");
    assertThat(made(german)).isEqualTo("made by 2022/463");
  }

  @Test
  void namesTheActsAVersionsTextNamesWhereThePublicationsOfficeListsNone() {
    var actWithUnlisted =
        new Act(
            AVSEC.id(),
            AVSEC.eli(),
            AVSEC.type(),
            AVSEC.titles(),
            AVSEC.dateOfDocument(),
            AVSEC.inForce(),
            AVSEC.endOfValidity(),
            List.of(),
            new Timeline(
                List.of(
                    AVSEC.timeline().versions().getFirst(),
                    new Version(
                        Version.Kind.CONSOLIDATED,
                        LocalDate.parse("2018-02-06"),
                        "02015R1998-20180206",
                        false,
                        List.of(),
                        AVSEC.timeline().versions().getFirst().languages(),
                        Map.of()))),
            AVSEC.dates(),
            AVSEC.amendments(),
            AVSEC.publications());
    var unlisted = actWithUnlisted.timeline().versions().getLast();
    var named =
        ReadingCard.of(
            HISTORY.of(actWithUnlisted, Language.ENG),
            unlisted,
            LocalDate.parse("2018-02-06"),
            TODAY,
            List.of(new ActIdentifier("32017R0815")),
            LAW.on(LAW.of(actWithUnlisted, Language.ENG, Map.of()), LocalDate.parse("2018-02-06")),
            ReadFixtures.inTheLanguage(actWithUnlisted, Language.ENG, TODAY),
            ReadFixtures.dates(actWithUnlisted, unlisted, LocalDate.parse("2018-02-06")),
            Citing.cite(actWithUnlisted),
            Citing.plain());
    assertThat(made(named)).isEqualTo("made by 2017/815");
    assertThat(named.published()).startsWith("2017/815: Commission Implementing Regulation");
  }

  @Test
  void startsTheActAsPublishedOnItsEntryIntoForceAndSaysWhenItApplied() {
    var published = card("2015-11-15", "2015-11-15", TODAY);
    assertThat(version(published))
        .isEqualTo(
            "A new text starts on this day · in force from 15 November 2015 · applied 1"
                + " February 2016 to 28 February 2016");
  }

  @Test
  void warnsOfAPendingAmendmentOnlyOnTheDaysThatTheActAppliesAndTheTextLacksIt() {
    var pending = card("2016-02-29", "2017-06-03", TODAY);
    assertThat(version(pending))
        .isEqualTo("From the text of 29 February 2016 · applied until 6 June 2017");
    assertThat(lines(pending))
        .containsExactly(
            new Line(
                "2017/815",
                "/eli/reg_impl/2015/1998/eng/history/32017R0815?on=2017-06-03",
                "applied from 1 June 2017 · Article 2 of 2017/815. The text shows it from 7 June"
                    + " 2017."));
    assertThat(pending.picker().on()).isEqualTo("2017-06-03");
    assertThat(card("2016-02-29", "2017-05-01", TODAY).status().size()).isZero();
    assertThat(card("2016-02-29", "2016-02-29", TODAY).status().size()).isZero();
  }

  @Test
  void warnsOfAProspectiveTextWhileTheActIsInForceButDoesNotApply() {
    assertThat(lines(card("2015-11-15", "2015-12-01", TODAY)))
        .containsExactly(
            new Line(
                "2015/1998",
                null,
                "was in force and did not apply yet. It applied from 1 February 2016 · Article 2 of"
                    + " 2015/1998."));
    // The tense obeys the day: for the same day as today, the act "is in force".
    assertThat(
            lines(card("2015-11-15", "2015-12-01", LocalDate.of(2015, 12, 1))).getFirst().words())
        .isEqualTo(
            "is in force and does not apply yet. It applies from 1 February 2016 · Article 2 of"
                + " 2015/1998.");
    assertThat(card("2015-11-15", "2016-02-01", TODAY).status().size()).isZero();
  }

  @Test
  void showsTheDayAndADashBeforeTheFirstVersion() {
    var before =
        ReadingCard.before(
            HISTORY.of(AVSEC, Language.ENG),
            LocalDate.parse("2015-01-01"),
            Citing.cite(AVSEC),
            Citing.plain());
    assertThat(title(before)).isEqualTo("2015/1998 · the law on 1 Jan 2015");
    assertThat(before.day()).isEqualTo(LocalDate.parse("2015-01-01"));
    assertThat(Jsoup.parse(ReadComponents.readingCard(WORDS, before)).select(".asked").text())
        .isEqualTo("1 January 2015");
    assertThat(before.version()).isEmpty();
    assertThat(before.made()).isNull();
    assertThat(before.celex()).isNull();
    assertThat(before.picker().on()).isEqualTo("2015-01-01");
  }

  @Test
  void saysThatAnAgreementAppliesProvisionallyAndIsNotInForce() {
    var mercosur = RecordedActs.act(new ActIdentifier("22026A00184"));
    var first = mercosur.timeline().versions().getFirst();
    var asked = LocalDate.of(2026, 6, 1);

    var card =
        ReadingCard.of(
            HISTORY.of(mercosur, Language.ENG),
            first,
            asked,
            asked,
            List.of(),
            LAW.on(LAW.of(mercosur, Language.ENG, Map.of()), asked),
            ReadFixtures.inTheLanguage(mercosur, Language.ENG, asked),
            ReadFixtures.dates(mercosur, first, asked),
            Citing.cite(mercosur),
            Citing.plain());

    assertThat(lines(card))
        .containsExactly(
            new Line(
                "22026A00184",
                null,
                "applies provisionally. It is not yet in force, and its entry into force is not"
                    + " known. It applies provisionally from 1 May 2026 · Article 23.3.2 of"
                    + " 22026A00184. 22026X00868 set the day."));
  }

  /** The card of the version of {@code version}, asked for on {@code asked}, in English. */
  private static ReadingCard card(String version, String asked, LocalDate today) {
    return ReadingCard.of(
        HISTORY.of(AVSEC, Language.ENG),
        version(version),
        LocalDate.parse(asked),
        today,
        List.of(),
        LAW.on(LAW.of(AVSEC, Language.ENG, Map.of()), LocalDate.parse(asked)),
        ReadFixtures.inTheLanguage(AVSEC, Language.ENG, today),
        ReadFixtures.dates(AVSEC, version(version), LocalDate.parse(asked)),
        Citing.cite(AVSEC),
        Citing.plain());
  }

  /** A status line, in English. */
  private record Line(String act, @Nullable String href, String words) {}

  private static final Words WORDS = Words.in(Locale.UK);

  private static String title(ReadingCard card) {
    return WORDS.text(card.title());
  }

  /** Returns the parts of the version line, with the " · " that the card puts between them. */
  private static String version(ReadingCard card) {
    return card.version().stream().map(WORDS::text).collect(Collectors.joining(" · "));
  }

  private static Version version(String date) {
    return AVSEC.timeline().startingOn(LocalDate.parse(date)).orElseThrow();
  }

  private static String made(ReadingCard card) {
    return WORDS.text(Objects.requireNonNull(card.made()));
  }

  /** Returns the first status lines, each with its sentences and a space between them. */
  private static List<Line> lines(ReadingCard card) {
    return card.status().lines().stream()
        .map(line ->
            new Line(
                line.act(),
                line.href(),
                line.words().stream().map(WORDS::text).collect(Collectors.joining(" "))))
        .toList();
  }
}
