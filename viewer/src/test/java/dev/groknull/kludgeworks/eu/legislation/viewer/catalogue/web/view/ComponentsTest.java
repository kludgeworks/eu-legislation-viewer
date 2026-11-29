// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests the components of the catalogue with their fixtures: each fixture is written in English,
 * and each word that a component shows comes from the bundle ({@link Fixture#notFromTheBundle}).
 */
class ComponentsTest {
  static Stream<Fixture> fixtures() {
    return Stream.of(
            HistoryFixtures.all(),
            AmendingFixtures.all(),
            HomeFixtures.all(),
            HandbookFixtures.all(),
            ReadFixtures.all(),
            CompareFixtures.all())
        .flatMap(List::stream);
  }

  @Test
  void eachComponentHasAFixture() {
    assertThat(fixtures().map(Fixture::component).distinct())
        .containsExactly(
            "actStatus",
            "amendingActs",
            "daysBetween",
            "corrigenda",
            "journalLink",
            "amendingStatus",
            "changeGroups",
            "changeSequence",
            "findAct",
            "looking",
            "searchResults",
            "handbookContents",
            "readingCard",
            "failurePanel",
            "period");
  }

  @ParameterizedTest
  @MethodSource("fixtures")
  void writesTheFixtureInEnglish(Fixture fixture) {
    assertThat(Jsoup.parse(fixture.written(Words.in(Locale.UK))).text()).isNotBlank();
  }

  @ParameterizedTest
  @MethodSource("fixtures")
  void eachWordOfTheFixtureIsFromTheBundle(Fixture fixture) {
    var found = fixture.notFromTheBundle();

    assertThat(found.letters()).as("the letters without a mark in: %s", found.text()).isEmpty();
  }
}
