// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.Fixture;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.util.Locale;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests the components of the comparison with their fixtures: each fixture is written in English,
 * and each word that a component shows comes from the bundle ({@link Fixture#notFromTheBundle}).
 */
class ComponentsTest {

  static Stream<Fixture> fixtures() {
    return ComponentFixtures.all().stream();
  }

  @Test
  void eachComponentHasAFixture() {
    assertThat(fixtures().map(Fixture::component).distinct())
        .containsExactly("controls", "sidenote", "annexFold");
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

  @Test
  void theSidenoteHasTheKindOfItsDifferenceAndTheToneOfAChangeThatDidNotApplyYet() {
    var written =
        fixtures()
            .filter(fixture -> fixture.name().startsWith("A change that did not apply"))
            .map(fixture -> Jsoup.parse(fixture.written(Words.in(Locale.UK))))
            .findFirst()
            .orElseThrow();

    var sidenote = written.selectFirst("aside.sidenote");
    assertThat(sidenote).isNotNull();
    assertThat(sidenote.attr("data-kind")).isEqualTo("changed");
    assertThat(sidenote.attr("data-tone")).isEqualTo("warn");
    assertThat(sidenote.select(".prospective").text())
        .isEqualTo("2026/449 did not apply yet on 1 October 2026");
  }
}
