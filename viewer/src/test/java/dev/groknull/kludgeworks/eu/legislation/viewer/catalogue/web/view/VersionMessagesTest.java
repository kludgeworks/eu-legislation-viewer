// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ResourceType;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Tests how a card states the period of an act as published that applies in part, and what it says
 * of a version that has no text in the language.
 */
class VersionMessagesTest {
  private static final ActIdentifier AI = new ActIdentifier("32024R1689");
  // The date of document of 32024R1689 in Cellar (cdm:work_date_document).
  private static final LocalDate ADOPTED = LocalDate.of(2024, 6, 13);
  private static final LocalDate IN_FORCE = LocalDate.of(2024, 8, 1);
  private static final LocalDate TODAY = LocalDate.of(2026, 11, 12);
  private static final ActDate.Clause CLAUSE =
      new ActDate.Clause(
          null,
          null,
          List.of(new ActDate.Provision(ActDate.Provision.Type.ARTICLE, "113")),
          List.of(),
          List.of(),
          "");

  private static Act act(List<ActDate> dates) {
    var original = Version.original(IN_FORCE, AI, EnumSet.allOf(Language.class), Map.of());
    return new Act(
        AI,
        null,
        new ResourceType("REG"),
        Map.of(),
        ADOPTED,
        true,
        null,
        List.of(),
        new Timeline(List.of(original)),
        new ActDates(AI, dates, Map.of()),
        List.of(),
        Map.of());
  }

  private static String period(Act act) {
    var words = Words.in(Locale.UK);
    var first = act.timeline().versions().getFirst();
    return VersionMessages.period(
            first,
            TODAY,
            ReadFixtures.inTheLanguage(act, Language.ENG, TODAY),
            ReadFixtures.dates(act, first, TODAY),
            Position.FIRST)
        .stream()
        .map(words::text)
        .collect(Collectors.joining(" · "));
  }

  @Test
  void spellsOutWhenAnActAppliesInPartAndWhenInFull() {
    var act =
        act(
            List.of(
                new ActDate(IN_FORCE, Kind.ENTRY_INTO_FORCE, false, CLAUSE),
                new ActDate(LocalDate.of(2025, 2, 2), Kind.APPLICATION, true, CLAUSE),
                new ActDate(LocalDate.of(2026, 8, 2), Kind.APPLICATION, false, CLAUSE)));

    assertThat(period(act))
        .startsWith(
            "In force from 1 August 2024 · applies in part from 2 February 2025, in full from 2"
                + " August 2026");
  }

  @Test
  void namesTheClauseThatSetsTheOtherDatesOfAnActWithNoDateForTheWholeAct() {
    var act =
        act(
            List.of(
                new ActDate(IN_FORCE, Kind.ENTRY_INTO_FORCE, false, CLAUSE),
                new ActDate(LocalDate.of(2025, 2, 2), Kind.APPLICATION, true, CLAUSE),
                new ActDate(null, Kind.APPLICATION, true, CLAUSE)));

    assertThat(period(act))
        .startsWith(
            "In force from 1 August 2024 · applies in part from 2 February 2025, and other parts"
                + " from dates set in Article 113");
  }

  @Test
  void saysNothingOfTheNextTextForAVersionWithNoTextInTheLanguage() {
    var avsec = RecordedActs.act(new ActIdentifier("32015R1998"));
    var version = avsec.timeline().startingOn(LocalDate.of(2021, 12, 31)).orElseThrow();

    assertThat(version.languages()).doesNotContain(Language.GLE);
    assertThat(
            VersionMessages.until(
                version,
                TODAY,
                ReadFixtures.inTheLanguage(avsec, Language.GLE, TODAY),
                ReadFixtures.dates(avsec, version, TODAY)))
        .isEmpty();
  }
}
