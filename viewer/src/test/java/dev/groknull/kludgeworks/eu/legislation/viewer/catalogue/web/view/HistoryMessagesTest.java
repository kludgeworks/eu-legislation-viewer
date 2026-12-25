// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Tests the messages of the state line of an act itself on a day, as the English bundle says them.
 * The act is 185/2010, which 2015/1998 repealed: Cellar gives 14 November 2015 as its end of
 * validity.
 */
class HistoryMessagesTest {
  private static final TheHistory HISTORY = CatalogueServices.get(TheHistory.class);

  private static final Act REPEALED = RecordedActs.act(new ActIdentifier("32010R0185"));
  private static final Words WORDS = Words.in(Locale.UK);

  @Test
  void saysThatARepealedActIsNoLongerInForceAndWhichActRepealedIt() {
    assertThat(own(LocalDate.of(2020, 1, 1), Tense.PRESENT))
        .isEqualTo(
            "Reg. (EU) 185/2010 is no longer in force. Its end of validity is 14 November 2015."
                + " 2015/1998 repealed it.");
  }

  @Test
  void saysItInThePastTenseForADayInThePast() {
    assertThat(own(LocalDate.of(2016, 1, 1), Tense.PAST))
        .startsWith("Reg. (EU) 185/2010 was no longer in force.");
  }

  @Test
  void givesTheStateFromTheDatesOnTheLastDayOfValidity() {
    assertThat(own(LocalDate.of(2015, 11, 14), Tense.PRESENT))
        .startsWith("Reg. (EU) 185/2010 applies.");
  }

  @Test
  void theTenseObeysTheDay() {
    var today = LocalDate.of(2021, 6, 1);

    assertThat(Tense.of(today.minusDays(1), today)).isEqualTo(Tense.PAST);
    assertThat(Tense.of(today, today)).isEqualTo(Tense.PRESENT);
    assertThat(Tense.of(today.plusDays(1), today)).isEqualTo(Tense.PRESENT);
  }

  /**
   * A day that Cellar did not give has the note of its source. A day that two or more dates give
   * has the note of the least certain source.
   */
  @Test
  void saysTheSourceOfADayThatCellarDidNotGive() {
    var phased = new ActIdentifier("32022R1190");
    var first = LocalDate.of(2022, 8, 1);
    var second = LocalDate.of(2026, 10, 15);
    var clause =
        new ActDate.Clause(
            ActDate.Anchor.PUBLICATION,
            1,
            List.of(new ActDate.Provision(ActDate.Provision.Type.ARTICLE, "2")),
            List.of(),
            List.of(),
            "DATPUB +1 V ART 2");
    var cellar = new ActDate(first, ActDate.Kind.APPLICATION, false, clause);
    var journal =
        new ActDate(
            first,
            ActDate.Kind.ENTRY_INTO_FORCE,
            false,
            false,
            clause,
            ActDate.Source.CLAUSE_AND_JOURNAL);
    var text =
        new ActDate(first, ActDate.Kind.APPLICATION, false, false, clause, ActDate.Source.TEXT);
    var notConfirmed =
        new ActDate(
            second, ActDate.Kind.APPLICATION, true, false, clause, ActDate.Source.NOT_CONFIRMED);

    assertThat(dates(phased, new Applying.From(first, false, List.of(cellar))))
        .isEqualTo("From 1 August 2022 · Article 2 of 2022/1190");
    assertThat(dates(phased, new Applying.From(first, false, List.of(journal))))
        .isEqualTo("From 1 August 2022 (from the Official Journal) · Article 2 of 2022/1190");
    assertThat(dates(phased, new Applying.From(first, false, List.of(journal, text))))
        .isEqualTo("From 1 August 2022 (from the enacted text) · Article 2 of 2022/1190");
    assertThat(dates(phased, new Applying.InForce(first, List.of(text))))
        .isEqualTo(
            "In force from 1 August 2022 (from the enacted text) · Article 2 of 2022/1190."
                + " The data does not give the day from which it applies.");
    assertThat(
            dates(
                phased,
                new Applying.FromMoreThanOneDay(
                    List.of(
                        new Applying.Start(first, true, true),
                        new Applying.Start(second, false, true)),
                    first,
                    List.of(journal, notConfirmed))))
        .isEqualTo(
            "Applies from more than one day: 1 August 2022 (from the Official Journal) and 15"
                + " October 2026 (the sources do not agree) · Article 2 of 2022/1190");
  }

  private static String dates(ActIdentifier act, Applying applying) {
    return WORDS.text(HistoryMessages.dates(Citing.plain().apply(act), applying));
  }

  private static String own(LocalDate day, Tense tense) {
    var history = HISTORY.of(REPEALED, Language.ENG).on(day, day);
    return HistoryMessages.own(
            history,
            Objects.requireNonNull(history.state()),
            tense,
            Citing.plain().apply(REPEALED.id()))
        .stream()
        .map(WORDS::text)
        .collect(Collectors.joining(" "));
  }
}
