// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment.Role;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.PlacesOfAText;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistoryOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests the history of an act and of its provisions. Most tests use a made-up act whose amending
 * acts have the kinds of dates that real acts have. The tests of the occurrences of a change use
 * 767/2008 as Cellar has it.
 */
class TheHistoryOfAnActTest {
  private static final TheHistory HISTORY = RuleBooks.catalogue(TheHistory.class);
  private static final PlacesOfAText PLACES = RuleBooks.catalogue(PlacesOfAText.class);
  private static final ActIdentifier BASE = new ActIdentifier("32018R1862");

  /** Enters into force and applies in part on one day. Applies in full from a later day. */
  private static final ActIdentifier PHASED = new ActIdentifier("32022R1190");

  /** Applies from a day that a clause sets by an event. Cellar does not know the day. */
  private static final ActIdentifier EVENT = new ActIdentifier("32021R1133");

  /** Has only an entry into force. */
  private static final ActIdentifier SIMPLE = new ActIdentifier("32019R0818");

  /** Cellar has no dates of it. A version integrates it. */
  private static final ActIdentifier UNDATED = new ActIdentifier("32020R0493");

  /** Corrects only the Polish text. */
  private static final ActIdentifier POLISH = new ActIdentifier("32021R1150");

  private static final ActIdentifier CORRIGENDUM = new ActIdentifier("32018R1862R(01)");
  private static final ActIdentifier CORRIGENDUM_OF_PHASED = new ActIdentifier("32022R1190R(01)");
  private static final ActIdentifier GERMAN_CORRIGENDUM = new ActIdentifier("32018R1862R(02)");

  private static final LocalDate IN_PART = LocalDate.of(2022, 8, 1);
  private static final LocalDate IN_FULL = LocalDate.of(2026, 10, 15);

  private static final Act ACT =
      new Act(
          BASE,
          null,
          new ResourceType("REG"),
          Map.of(),
          null,
          true,
          null,
          List.of(),
          new Timeline(
              List.of(
                  Version.original(
                      LocalDate.of(2018, 12, 27), BASE, EnumSet.allOf(Language.class), Map.of()),
                  version("2019-06-11", SIMPLE, CORRIGENDUM, GERMAN_CORRIGENDUM),
                  version("2020-05-01", UNDATED),
                  version("2022-08-01", PHASED, CORRIGENDUM_OF_PHASED))),
          new ActDates(
              BASE,
              List.of(),
              Map.of(
                  PHASED,
                  List.of(
                      date(IN_PART, ActDate.Kind.ENTRY_INTO_FORCE, false),
                      date(IN_PART, ActDate.Kind.APPLICATION, true),
                      date(IN_FULL, ActDate.Kind.APPLICATION, false)),
                  EVENT,
                  List.of(
                      date(LocalDate.of(2021, 8, 2), ActDate.Kind.ENTRY_INTO_FORCE, false),
                      date(null, ActDate.Kind.APPLICATION, false)),
                  SIMPLE,
                  List.of(date(LocalDate.of(2019, 6, 11), ActDate.Kind.ENTRY_INTO_FORCE, false)),
                  POLISH,
                  List.of(date(LocalDate.of(2021, 8, 3), ActDate.Kind.ENTRY_INTO_FORCE, false)))),
          List.of(
              change(PHASED, "AR 79 PA 7", IN_PART, Set.of()),
              change(PHASED, "AR 3 PO 8", IN_FULL, Set.of()),
              change(PHASED, "AR 20 PA 1", IN_FULL, Set.of()),
              change(EVENT, "AR 18a", null, Set.of()),
              change(POLISH, "AR 4", LocalDate.of(2021, 8, 3), Set.of(Language.POL))),
          Map.of(
              CORRIGENDUM,
              new Publication(null, Map.of(Language.ENG, "Corrigendum"), null),
              GERMAN_CORRIGENDUM,
              new Publication(null, Map.of(Language.DEU, "Berichtigung"), null)));

  @Test
  void findsCorrigendaInOtherVersionsWhenTheLanguageHasNone() {
    var day = LocalDate.of(2019, 6, 11);
    var english =
        new Version(
            Version.Kind.CONSOLIDATED,
            day,
            "02018R1862-20190611",
            false,
            List.of(CORRIGENDUM),
            Set.of(Language.ENG),
            Map.of());
    var act =
        new Act(
            BASE,
            null,
            ACT.type(),
            Map.of(),
            null,
            true,
            null,
            List.of(),
            new Timeline(List.of(english)),
            ACT.dates(),
            List.of(),
            Map.of());

    assertThat(RuleBooks.catalogue(TheVersions.class).versions(act, Language.GLE)).isEmpty();
    assertThat(HISTORY.corrigendaOf(act, BASE, Language.GLE)).containsExactly(CORRIGENDUM);
  }

  private static Version version(String day, ActIdentifier... integrates) {
    return new Version(
        Version.Kind.CONSOLIDATED,
        LocalDate.parse(day),
        "02018R1862-" + day.replace("-", ""),
        false,
        List.of(integrates),
        EnumSet.allOf(Language.class),
        Map.of());
  }

  private static ActDate date(@Nullable LocalDate day, ActDate.Kind kind, boolean forPart) {
    return new ActDate(
        day, kind, forPart, new ActDate.Clause(null, null, List.of(), List.of(), List.of(), ""));
  }

  private static Amendment change(
      ActIdentifier act, String place, @Nullable LocalDate from, Set<Language> languages) {
    return new Amendment(
        act, new Location(place), PlaceWords.of(place), Role.REPLACEMENT, from, null, languages);
  }

  @Test
  void actsWithoutADayOfPublicationAreInTheSequenceOfTheirCelexNumbers() {
    // The edge of the-order-of-the-amending-acts: Cellar gives no day of publication.
    assertThat(HISTORY.amendingActsOf(ACT, Language.ENG))
        .containsExactly(SIMPLE, UNDATED, EVENT, PHASED);
  }

  @Test
  void anActWithoutDatesChangesTheActOnNoDay() {
    // The edge of the-days-of-change: Cellar has no dates of the act.
    assertThat(HISTORY.daysOfChange(HISTORY.of(ACT, Language.ENG).amendingActs()).values())
        .noneMatch(acts -> acts.contains(UNDATED));
  }

  @Test
  void theOccurrencesOfAChangeThatTheFirstTextDoesNotHaveAreThoseOfTheTextBefore() {
    // 767/2008: 2021/1152 changed its annex. The text of 3 August 2021 has two annexes, and the
    // text of 11 June 2019 has one.
    assertThat(
            HISTORY.occurrencesOf(
                changeOf767("32021R1152", "AN"), textOf767("2021-08-03"), textOf767("2019-06-11")))
        .containsExactly("anx");
  }

  @Test
  void aChangeAtAPlaceThatTheTwoTextsDoNotHaveHasNoOccurrences() {
    // 767/2008: 2021/1134 inserted article 9a. The two texts do not have it.
    assertThat(
            HISTORY.occurrencesOf(
                changeOf767("32021R1134", "AR 9a"),
                textOf767("2021-08-03"),
                textOf767("2019-06-11")))
        .isEmpty();
  }

  private static final Act ACT_767 = RecordedActs.act(new ActIdentifier("32008R0767"));

  private static TextTags textOf767(String day) {
    return SampleTexts.of(ACT_767, null).entrySet().stream()
        .filter(each -> each.getKey().date().equals(LocalDate.parse(day)))
        .findFirst()
        .map(Map.Entry::getValue)
        .orElseThrow();
  }

  private static Amendment changeOf767(String celex, String location) {
    return ACT_767.amendments().stream()
        .filter(each -> each.act().celex().equals(celex))
        .filter(each -> each.location().code().equals(location))
        .findFirst()
        .orElseThrow();
  }

  /** The tags of a text of the act, with the occurrences that the changes of the act are at. */
  private static final TextTags TEXT =
      new TextTags(
          List.of(
              "art_3",
              "art_3/pnt_8",
              "art_20",
              "art_20/par_1",
              "art_20/par_1/pnt_a",
              "art_21",
              "art_21/par_1",
              "art_22",
              "art_22/par_1"),
          Set.of(
              "art_3",
              "art_3/pnt_8",
              "art_20",
              "art_20/par_1",
              "art_20/par_1/pnt_a",
              "art_21",
              "art_21/par_1",
              "art_22",
              "art_22/par_1"),
          Map.of(
              PHASED,
              Set.of("art_20/par_1"),
              SIMPLE,
              Set.of("art_20/par_1", "art_22/par_1"),
              BASE,
              Set.of("art_20/par_1")),
          Map.of(),
          Set.of(PHASED, SIMPLE, BASE),
          Map.of(),
          Map.of(),
          Set.of());

  @Test
  void theOccurrencesWithAChangeOfTheirOwnAreThePlacesThatTheTextHas() {
    assertThat(
            TheHistoryOfAnAct.changedOccurrences(
                    PLACES.places(ACT, TEXT), Language.ENG, Set.of(PHASED, SIMPLE))
                .keySet())
        .containsExactly("art_3/pnt_8", "art_20/par_1");
  }
}
