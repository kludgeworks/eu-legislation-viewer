// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.State;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests the words for a change whose state on a day the data does not give, as the English bundle
 * says them. The acts are 2019/413, which applies from a day that a clause sets by an event, and
 * 2022/1190, which applies from more than one day.
 */
class ChangeMessagesTest {
  private static final Act ACT = RecordedActs.act(new ActIdentifier("32018R1862"));
  private static final ActIdentifier EVENT = new ActIdentifier("32019R0413");
  private static final ActIdentifier PHASED = new ActIdentifier("32022R1190");
  private static final LocalDate FIRST = LocalDate.of(2022, 8, 1);
  private static final LocalDate SECOND = LocalDate.of(2026, 10, 15);
  private static final ActDate.Clause CLAUSE =
      new ActDate.Clause(
          ActDate.Anchor.PUBLICATION,
          1,
          List.of(new ActDate.Provision(ActDate.Provision.Type.ARTICLE, "2")),
          List.of(),
          List.of(),
          "DATPUB +1 V ART 2");

  @Test
  void saysThatTheDataHasNoDatesForAnActWithout() {
    assertThat(unknown(EVENT, null)).isEqualTo("The data has no dates for this act.");
  }

  @Test
  void saysThatTheDataDoesNotGiveTheDayOfAnActThatIsInForce() {
    assertThat(unknown(EVENT, new Applying.InForce(LocalDate.of(2019, 3, 15), List.of())))
        .isEqualTo("The data does not give the day from which this applies.");
  }

  @Test
  void saysNothingForAChangeOfAnActWhoseDayAClauseSets() {
    var undated =
        new ActDate(
            null,
            ActDate.Kind.APPLICATION,
            false,
            new ActDate.Clause(null, null, List.of(), List.of(), List.of(), ""));

    assertThat(unknown(EVENT, new Applying.SetBy(List.of(undated)))).isNull();
  }

  @Test
  void givesTheDaysOfAnActFromMoreThanOneDayAsAlternatives() {
    var parts =
        new Applying.FromMoreThanOneDay(
            List.of(
                new Applying.Start(FIRST, true, true), new Applying.Start(SECOND, false, false)),
            FIRST,
            List.of());

    assertThat(unknown(PHASED, parts))
        .isEqualTo(
            "The data does not say from which of these days this change applies: 1 August 2022 or"
                + " 15 October 2026.");
  }

  @Test
  void givesTheSourceOfEachDayThatCellarDidNotGiveAndTheClause() {
    var fromJournal =
        new ActDate(
            FIRST,
            ActDate.Kind.ENTRY_INTO_FORCE,
            false,
            false,
            CLAUSE,
            ActDate.Source.CLAUSE_AND_JOURNAL);
    var notConfirmed =
        new ActDate(
            SECOND, ActDate.Kind.APPLICATION, true, false, CLAUSE, ActDate.Source.NOT_CONFIRMED);
    var parts =
        new Applying.FromMoreThanOneDay(
            List.of(new Applying.Start(FIRST, true, true), new Applying.Start(SECOND, false, true)),
            FIRST,
            List.of(fromJournal, notConfirmed));

    assertThat(unknown(PHASED, parts))
        .isEqualTo(
            "The data does not say from which of these days this change applies: 1 August 2022"
                + " (from the Official Journal) or 15 October 2026 (the sources do not agree) ·"
                + " Article 2 of 2022/1190.");
  }

  /** Returns the statement of a change of {@code amending} whose state the data does not give. */
  private static @Nullable String unknown(ActIdentifier amending, @Nullable Applying whole) {
    var statement =
        ChangeMessages.statement(
            ACT,
            new Cited(amending, Citing.plain().apply(amending)),
            null,
            State.NOT_KNOWN,
            whole,
            Tense.PRESENT);
    return statement == null ? null : Words.in(Locale.UK).text(statement);
  }
}
