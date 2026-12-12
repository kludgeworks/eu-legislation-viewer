// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.jsoup.parser.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** The theme switch of the site bar. */
class ThemeSwitchTest {
  private static final Words ENGLISH = Words.in(Words.SOURCE);
  private static final String HERE = "/?q=rail&type=regulation";

  @ParameterizedTest
  @MethodSource("choices")
  void pressesTheChosenThemeAndClosesEachIcon(Words words, Theme theme) {
    var html = Jsoup.parseBodyFragment(ThemeSwitchFixtures.themeSwitch(words, theme, HERE)).body();

    assertThat(html.select("button[aria-pressed=true]").eachAttr("value"))
        .containsExactly(theme.code());
    assertThat(html.select("svg.icon > circle, svg.icon > rect, svg.icon > path"))
        .noneMatch(shape -> shape.tag().is(Tag.SeenSelfClose));
  }

  @Test
  void writesTheRawSystemChoice() {
    assertThat(ThemeSwitchFixtures.themeSwitch(ENGLISH, Theme.SYSTEM, HERE))
        .isEqualTo(
            "<theme-switch>"
                + "<form method=\"post\" action=\"/theme\" role=\"group\""
                + " aria-label=\"Colour theme\" class=\"theme-switch\">"
                + "<input type=\"hidden\" name=\"back\" value=\"/?q=rail&amp;type=regulation\">"
                + "<button name=\"set\" value=\"light\" title=\"Light\" aria-label=\"Light\""
                + " aria-pressed=\"false\" class=\"choice\">"
                + "<svg viewBox=\"0 0 16 16\" aria-hidden=\"true\" class=\"icon\">"
                + "<circle cx=\"8\" cy=\"8\" r=\"3\"></circle>"
                + "<path d=\"M8 1v2M8 13v2M1 8h2M13 8h2M3 3l1.4 1.4M11.6 11.6 13 13"
                + "M3 13l1.4-1.4M11.6 4.4 13 3\"></path></svg></button>"
                + "<button name=\"set\" value=\"system\" title=\"Follow the system\""
                + " aria-label=\"Follow the system\" aria-pressed=\"true\" class=\"choice\">"
                + "<svg viewBox=\"0 0 16 16\" aria-hidden=\"true\" class=\"icon\">"
                + "<rect x=\"1.5\" y=\"2.5\" width=\"13\" height=\"9\" rx=\"1\"></rect>"
                + "<path d=\"M5.5 14.5h5M8 11.5v3\"></path></svg></button>"
                + "<button name=\"set\" value=\"dark\" title=\"Dark\" aria-label=\"Dark\""
                + " aria-pressed=\"false\" class=\"choice\">"
                + "<svg viewBox=\"0 0 16 16\" aria-hidden=\"true\" class=\"icon\">"
                + "<path d=\"M13.5 9.5A5.5 5.5 0 0 1 6.5 2.5a5.5 5.5 0 1 0 7 7z\"></path>"
                + "</svg></button></form></theme-switch>");
  }

  private static Stream<Arguments> choices() {
    return Stream.of(ENGLISH, Words.pseudo())
        .flatMap(words ->
            Arrays.stream(Theme.values())
                .map(
                    theme -> Arguments.argumentSet(words.language() + ", " + theme, words, theme)));
  }
}
