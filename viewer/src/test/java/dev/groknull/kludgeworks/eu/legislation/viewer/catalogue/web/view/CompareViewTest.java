// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Rendering;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.jsoup.Jsoup;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests the words of the head of the Compare page of 2015/1998. The versions, the dates and the
 * changes are Cellar's, recorded. 2017/815 and 2019/103 each replaced point 4.1.3.1 of the Annex.
 */
class CompareViewTest {
  private static final TheHistory HISTORY = CatalogueServices.get(TheHistory.class);

  static final Act AVSEC = RecordedActs.act(new ActIdentifier("32015R1998"));
  static final LocalDate TODAY = LocalDate.of(2026, 11, 17);
  static final String POINT = "anx/pnt_4.1.3.1";
  static final List<String> OCCURRENCES =
      List.of("anx", "anx/pnt_4", "anx/pnt_4.1", "anx/pnt_4.1.3", POINT);
  static final Words WORDS = Words.in(Locale.UK);
  static final Version FROM = AVSEC.timeline().startingOn(LocalDate.of(2016, 2, 29)).orElseThrow();
  static final Version TO = AVSEC.timeline().startingOn(LocalDate.of(2017, 6, 7)).orElseThrow();
  static final Version LATEST =
      AVSEC.timeline().startingOn(LocalDate.of(2026, 10, 1)).orElseThrow();
  static final LocalDate FROM_DAY = LocalDate.of(2016, 3, 15);
  static final LocalDate TO_DAY = LocalDate.of(2017, 6, 3);

  @Test
  void showsTheTwoDaysAsTheReaderGaveThemAndTheAmendingActsBetweenThem() {
    var view =
        CompareView.of(
            HISTORY.comparedDays(HISTORY.of(AVSEC, Language.ENG), FROM, TO, null, TO_DAY, Map.of()),
            FROM_DAY,
            TO_DAY,
            null,
            TODAY,
            Citing.cite(AVSEC),
            Citing.plain());

    assertThat(text(view.heading())).isEqualTo("2015/1998 on two days");
    assertThat(text(view.days())).isEqualTo("From 15 March 2016 to 3 June 2017.");
    assertThat(view.picker().from()).isEqualTo("2016-03-15");
    assertThat(view.picker().on()).isEqualTo("2017-06-03");
    assertThat(view.picker().single()).isEqualTo("/eli/reg_impl/2015/1998/eng/history");
    assertThat(view.picker().range()).isEqualTo("/eli/reg_impl/2015/1998/eng/compare");
    assertThat(text(view.said()))
        .isEqualTo("1 amending act changed 2015/1998 between these days: 2017/815.");
    assertThat(html(view.said()))
        .contains(
            "<a href=\"/eli/reg_impl/2015/1998/eng/history/32017R0815?on=2017-06-03\">2017/815</a>");
    assertThat(view.whole()).isNull();
    assertThat(view.steps()).isEmpty();
  }

  @Test
  void saysThatNoAmendingActChangedTheActWhereTheTwoDaysHaveOneText() {
    var view =
        CompareView.of(
            HISTORY.comparedDays(
                HISTORY.of(AVSEC, Language.ENG), FROM, FROM, null, TO_DAY, Map.of()),
            FROM_DAY,
            TO_DAY,
            null,
            TODAY,
            Citing.cite(AVSEC),
            Citing.plain());

    assertThat(text(view.said()))
        .isEqualTo("No amending act changed 2015/1998 between these days.");
  }

  @Test
  void listsTheStepsOfOneProvisionOldestFirstAndLinksToTheWholeAct() {
    var view =
        CompareView.of(
            HISTORY.comparedDays(
                HISTORY.of(AVSEC, Language.ENG),
                FROM,
                LATEST,
                POINT,
                TODAY,
                Map.of(
                    LATEST,
                    new TextTags(
                        OCCURRENCES,
                        Set.copyOf(OCCURRENCES),
                        Map.of(),
                        Map.of(),
                        Set.of(),
                        Map.of(),
                        Map.of(),
                        Set.of()))),
            FROM_DAY,
            TODAY,
            POINT,
            TODAY,
            Citing.cite(AVSEC),
            Citing.plain());

    assertThat(text(view.heading()))
        .endsWith(" of 2015/1998 on two days")
        .doesNotContain("A provision");
    assertThat(view.picker().occurrence()).isEqualTo(POINT);
    assertThat(text(view.said()))
        .contains(" amending acts changed ", " between these days: ", "2017/815", " and ")
        .doesNotContain("this provision")
        .endsWith(".");
    var own =
        view.steps().stream()
            .filter(line -> "replaced it.".equals(WORDS.text(line.words())))
            .toList();
    assertThat(own).extracting(ProvisionView.Line::act).containsExactly("2017/815", "2019/103");
    assertThat(view.whole())
        .isEqualTo("/eli/reg_impl/2015/1998/eng/compare?from=2016-03-15&to=2026-11-17");
  }

  @Test
  void aDayBeforeTheFirstTextHasTheDaysAndNoActs() {
    var view =
        CompareView.before(
            HISTORY.of(AVSEC, Language.ENG),
            LocalDate.of(2000, 1, 1),
            TO_DAY,
            Citing.cite(AVSEC),
            Citing.plain());

    assertThat(text(view.days())).isEqualTo("From 1 January 2000 to 3 June 2017.");
    assertThat(view.picker().from()).isEqualTo("2000-01-01");
    assertThat(view.picker().on()).isEqualTo("2017-06-03");
    assertThat(view.said()).isNull();
  }

  /** Returns the words of {@code message}, without its links. */
  private static String text(@Nullable Message message) {
    return Jsoup.parse(html(message)).text();
  }

  private static String html(@Nullable Message message) {
    assertThat(message).isNotNull();
    return Rendering.said(WORDS, message);
  }
}
