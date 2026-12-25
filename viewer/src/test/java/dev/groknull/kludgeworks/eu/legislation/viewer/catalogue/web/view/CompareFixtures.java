// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ComparedDays;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.CompareComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * The fixtures of the component of the Compare page that is the catalogue's: the period of a
 * comparison. Each is the comparison of 2015/1998 on two real days, from the recorded answers of
 * Cellar ({@link RecordedActs}). Today is 17 November 2026 for each of them.
 */
final class CompareFixtures {
  private static final TheHistory HISTORY = CatalogueServices.get(TheHistory.class);

  private static final LocalDate TODAY = LocalDate.of(2026, 11, 17);
  private static final Act AVSEC = RecordedActs.act(new ActIdentifier("32015R1998"));
  private static final String POINT = "anx/pnt_4.1.3.1";

  private CompareFixtures() {}

  /** Returns the fixtures. */
  static List<Fixture> all() {
    var first = starting(LocalDate.of(2016, 2, 29));
    var second = starting(LocalDate.of(2017, 6, 7));
    var latest = starting(LocalDate.of(2026, 10, 1));
    var overTime = HISTORY.of(AVSEC, Language.ENG);
    return List.of(
        period(
            "Two days with one amending act between them",
            compared(first, second, null, LocalDate.of(2017, 6, 3), Map.of()),
            LocalDate.of(2016, 3, 15),
            LocalDate.of(2017, 6, 3),
            null),
        period(
            "Two days with many amending acts between them",
            compared(first, latest, null, TODAY, Map.of()),
            LocalDate.of(2016, 3, 15),
            TODAY,
            null),
        period(
            "Two days that have one text",
            compared(first, first, null, LocalDate.of(2017, 6, 3), Map.of()),
            LocalDate.of(2016, 3, 15),
            LocalDate.of(2017, 6, 3),
            null),
        period(
            "One provision on two days",
            compared(
                first,
                latest,
                POINT,
                TODAY,
                Map.of(
                    latest,
                    new TextTags(
                        List.of("anx", "anx/pnt_4", "anx/pnt_4.1", "anx/pnt_4.1.3", POINT),
                        Set.of("anx", "anx/pnt_4", "anx/pnt_4.1", "anx/pnt_4.1.3", POINT),
                        Map.of(),
                        Map.of(),
                        Set.of(),
                        Map.of(),
                        Map.of(),
                        Set.of()))),
            LocalDate.of(2016, 3, 15),
            TODAY,
            POINT),
        period(
            "A first day before the first text of the act",
            CompareView.before(
                overTime,
                LocalDate.of(2015, 1, 1),
                LocalDate.of(2017, 6, 3),
                Citing.cite(AVSEC),
                Citing.plain())));
  }

  private static Version starting(LocalDate day) {
    return AVSEC.timeline().startingOn(day).orElseThrow();
  }

  private static ComparedDays compared(
      Version from,
      Version to,
      @Nullable String occurrence,
      LocalDate toDay,
      Map<Version, TextTags> tags) {
    return HISTORY.comparedDays(HISTORY.of(AVSEC, Language.ENG), from, to, occurrence, toDay, tags);
  }

  private static Fixture period(
      String name,
      ComparedDays compared,
      LocalDate fromDay,
      LocalDate toDay,
      @Nullable String occurrence) {
    return period(
        name,
        CompareView.of(
            compared, fromDay, toDay, occurrence, TODAY, Citing.cite(AVSEC), Citing.plain()));
  }

  private static Fixture period(String name, CompareView compare) {
    return new Fixture(
        "catalogue",
        "period",
        name,
        Map.of("compare", compare),
        words -> CompareComponents.period(words, compare));
  }
}
