// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TimelineTest {
  private static final TheVersions VERSIONS = RuleBooks.catalogue(TheVersions.class);
  static final ActIdentifier ACT = new ActIdentifier("32015R1998");
  static final Version ORIGINAL =
      Version.original(LocalDate.of(2015, 11, 15), ACT, EnumSet.allOf(Language.class), Map.of());
  static final Version FIRST = consolidated("2016-02-29", false);
  static final Version INTERIM = consolidated("2026-10-01", true);
  static final Timeline TIMELINE = new Timeline(List.of(ORIGINAL, FIRST, INTERIM));

  @Test
  void aVersionAppliesFromItsDateUntilTheNextOnes() {
    assertThat(VERSIONS.applicableOn(TIMELINE, LocalDate.of(2015, 11, 15))).hasValue(ORIGINAL);
    assertThat(VERSIONS.applicableOn(TIMELINE, LocalDate.of(2016, 2, 28))).hasValue(ORIGINAL);
    assertThat(VERSIONS.applicableOn(TIMELINE, LocalDate.of(2016, 2, 29))).hasValue(FIRST);
    assertThat(VERSIONS.applicableOn(TIMELINE, LocalDate.of(2026, 9, 30))).hasValue(FIRST);
  }

  @Test
  void tellsEveryVersionThatAppliesOnADayAndTheDayTheyApplyUntil() {
    assertThat(VERSIONS.allApplicableOn(TIMELINE, LocalDate.of(2015, 11, 14))).isEmpty();
    assertThat(VERSIONS.allApplicableOn(TIMELINE, LocalDate.of(2016, 2, 28)))
        .containsExactly(ORIGINAL);
    assertThat(TIMELINE.nextStartAfter(LocalDate.of(2016, 2, 28))).hasValue(FIRST.date());
    assertThat(TIMELINE.nextStartAfter(LocalDate.of(2026, 10, 1))).isEmpty();
  }

  @Test
  void anInterimVersionAppliesOnceItsDateHasPassed() {
    assertThat(VERSIONS.applicableOn(TIMELINE, LocalDate.of(2026, 10, 1))).hasValue(INTERIM);
  }

  @Test
  void noVersionAppliesBeforeTheFirstAndTheLatestAppliesFromItsDateOn() {
    assertThat(VERSIONS.applicableOn(TIMELINE, LocalDate.of(2015, 11, 14))).isEmpty();
    assertThat(VERSIONS.applicableOn(TIMELINE, LocalDate.of(2099, 1, 1))).hasValue(INTERIM);
    assertThat(TIMELINE.first()).isEqualTo(ORIGINAL);
    assertThat(TIMELINE.latest()).isEqualTo(INTERIM);
    assertThat(INTERIM.isFuture(LocalDate.of(2026, 9, 30))).isTrue();
  }

  @Test
  void eachVersionKnowsItsNeighbours() {
    assertThat(TIMELINE.predecessor(ORIGINAL)).isEmpty();
    assertThat(TIMELINE.successor(ORIGINAL)).hasValue(FIRST);
    assertThat(TIMELINE.predecessor(INTERIM)).hasValue(FIRST);
    assertThat(TIMELINE.successor(INTERIM)).isEmpty();
  }

  @Test
  void findsTheVersionsBeforeAndAfterAnyDay() {
    var day = LocalDate.of(2020, 1, 1);
    assertThat(TIMELINE.lastBefore(day)).hasValue(FIRST);
    assertThat(TIMELINE.firstAfter(day)).hasValue(INTERIM);
    assertThat(TIMELINE.lastBefore(FIRST.date())).hasValue(ORIGINAL);
    assertThat(TIMELINE.firstAfter(INTERIM.date())).isEmpty();
    assertThat(TIMELINE.startsAfter(LocalDate.of(2015, 11, 14))).isTrue();
    assertThat(TIMELINE.startsAfter(ORIGINAL.date())).isFalse();
  }

  @Test
  void ordersTheVersionsByDate() {
    var timeline = new Timeline(List.of(INTERIM, ORIGINAL, FIRST));

    assertThat(timeline.versions()).containsExactly(ORIGINAL, FIRST, INTERIM);
    assertThat(timeline).isEqualTo(TIMELINE).hasSameHashCodeAs(TIMELINE);
  }

  @Test
  void refusesTwoVersionsOnOneDayOrNone() {
    var sameDay =
        new Version(
            Version.Kind.CONSOLIDATED,
            FIRST.date(),
            "02015R1998-X",
            false,
            List.of(),
            EnumSet.allOf(Language.class),
            Map.of());

    assertThatIllegalArgumentException().isThrownBy(() -> new Timeline(List.of(FIRST, sameDay)));
    assertThatIllegalArgumentException().isThrownBy(() -> new Timeline(List.of()));
  }

  @Test
  void allowsSameDayOriginalAndConsolidationWithDisjointLanguages() {
    var sameDayOriginal =
        Version.original(FIRST.date(), ACT, EnumSet.of(Language.ENG, Language.FRA), Map.of());
    var sameDayConsolidated =
        new Version(
            Version.Kind.CONSOLIDATED,
            FIRST.date(),
            "02015R1998-X",
            false,
            List.of(),
            EnumSet.of(Language.DEU, Language.FIN),
            Map.of());

    var timeline = new Timeline(List.of(sameDayConsolidated, sameDayOriginal));

    assertThat(timeline.versions()).containsExactly(sameDayOriginal, sameDayConsolidated);

    var english = VERSIONS.in(timeline, Language.ENG).orElseThrow();
    assertThat(english.versions()).containsExactly(sameDayOriginal);

    var german = VERSIONS.in(timeline, Language.DEU).orElseThrow();
    assertThat(german.versions()).containsExactly(sameDayConsolidated);

    assertThat(VERSIONS.in(timeline, Language.ITA)).isEmpty();
  }

  @Test
  void allowsSameDayVersionWhenLanguagesAreEmptyWhileFetching() {
    var sameDayOriginal =
        new Version(
            Version.Kind.ORIGINAL,
            FIRST.date(),
            "32015R1998",
            false,
            List.of(),
            EnumSet.of(Language.ENG),
            Map.of());
    var sameDayUnfetched =
        new Version(
            Version.Kind.CONSOLIDATED,
            FIRST.date(),
            "02015R1998-UNFETCHED",
            false,
            List.of(),
            Set.of(),
            Map.of());

    var timeline = new Timeline(List.of(sameDayUnfetched, sameDayOriginal));

    assertThat(timeline.versions()).containsExactly(sameDayOriginal, sameDayUnfetched);
    assertThat(VERSIONS.in(timeline, Language.ENG).orElseThrow().versions())
        .containsExactly(sameDayOriginal);
  }

  @Test
  void refusesLanguageAgnosticLookupsOnTimelineWithSameDayVersions() {
    var sameDayOriginal = Version.original(FIRST.date(), ACT, EnumSet.of(Language.ENG), Map.of());
    var sameDayConsolidated =
        new Version(
            Version.Kind.CONSOLIDATED,
            FIRST.date(),
            "02015R1998-X",
            false,
            List.of(),
            EnumSet.of(Language.DEU),
            Map.of());

    var timeline = new Timeline(List.of(sameDayConsolidated, sameDayOriginal));

    assertThatIllegalStateException()
        .isThrownBy(() -> VERSIONS.applicableOn(timeline, FIRST.date()));
    assertThatIllegalStateException().isThrownBy(() -> timeline.startingOn(FIRST.date()));
    assertThatIllegalStateException().isThrownBy(() -> timeline.predecessor(sameDayConsolidated));
    assertThatIllegalStateException().isThrownBy(() -> timeline.successor(sameDayOriginal));

    assertThat(VERSIONS.applicableOn(timeline, FIRST.date(), Language.ENG))
        .hasValue(sameDayOriginal);
    assertThat(VERSIONS.startingOn(timeline, FIRST.date(), Language.DEU))
        .hasValue(sameDayConsolidated);
    assertThat(VERSIONS.applicableOn(timeline, FIRST.date(), Language.FRA))
        .hasValue(sameDayOriginal);
    assertThat(
            VERSIONS.applicableOn(VERSIONS.in(timeline, Language.ENG).orElseThrow(), FIRST.date()))
        .hasValue(sameDayOriginal);
  }

  @Test
  void applicableOnDateReturnsVersionEvenWhenItLacksTheLanguage() {
    var withoutIrish =
        new Version(
            Version.Kind.CONSOLIDATED,
            LocalDate.of(2020, 1, 1),
            "02015R1998-20200101",
            false,
            List.of(),
            EnumSet.of(Language.ENG),
            Map.of());
    var timeline = new Timeline(List.of(ORIGINAL, withoutIrish, INTERIM));

    assertThat(VERSIONS.applicableOn(timeline, LocalDate.of(2020, 6, 1), Language.GLE))
        .hasValue(withoutIrish);
  }

  @Test
  void refusesTheNeighboursOfAnotherActsVersion() {
    var other = consolidated("2020-01-01", false);

    assertThatIllegalArgumentException().isThrownBy(() -> TIMELINE.successor(other));
  }

  @Test
  void aVersionIsFoundByTheDayItStartsOnOnly() {
    assertThat(TIMELINE.startingOn(LocalDate.of(2016, 2, 29))).hasValue(FIRST);
    assertThat(TIMELINE.startingOn(LocalDate.of(2016, 3, 1))).isEmpty();
  }

  @Test
  void theVersionsInALanguagePassOverThoseWithoutIt() {
    var withoutIrish =
        new Version(
            Version.Kind.CONSOLIDATED,
            LocalDate.of(2020, 1, 1),
            "02015R1998-20200101",
            false,
            List.of(),
            EnumSet.of(Language.ENG),
            Map.of());
    var timeline = new Timeline(List.of(ORIGINAL, withoutIrish, INTERIM));

    var irish = VERSIONS.in(timeline, Language.GLE).orElseThrow();

    assertThat(irish.versions()).containsExactly(ORIGINAL, INTERIM);
    assertThat(irish.successor(ORIGINAL)).hasValue(INTERIM);
    assertThat(VERSIONS.in(timeline, Language.ENG)).hasValue(timeline);
    assertThat(VERSIONS.in(new Timeline(List.of(withoutIrish)), Language.GLE)).isEmpty();
  }

  private static Version consolidated(String date, boolean interim) {
    return new Version(
        Version.Kind.CONSOLIDATED,
        LocalDate.parse(date),
        "02015R1998-" + date.replace("-", ""),
        interim,
        List.of(),
        EnumSet.allOf(Language.class),
        Map.of());
  }
}
