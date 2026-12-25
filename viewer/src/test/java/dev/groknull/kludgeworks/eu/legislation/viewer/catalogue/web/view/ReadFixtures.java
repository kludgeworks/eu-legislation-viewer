// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.PageDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ReadComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Failure;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The fixtures of the components of the Read page. Each of them is the page of a real act on a real
 * day, from the recorded answers of Cellar ({@link RecordedActs}). Thus a fixture shows what a
 * reader sees. Today is 1 June 2026 for each of them.
 */
final class ReadFixtures {
  private static final TheHistory HISTORY = CatalogueServices.get(TheHistory.class);
  private static final TheLawOfAnAct LAW = CatalogueServices.get(TheLawOfAnAct.class);
  private static final DatesOfAnAct DATES = CatalogueServices.get(DatesOfAnAct.class);

  private static final LocalDate TODAY = LocalDate.of(2026, 6, 1);
  private static final Act AVSEC = RecordedActs.act(new ActIdentifier("32015R1998"));
  private static final String SELF = "/eli/reg_impl/2015/1998/2021-12-31/eng";

  private ReadFixtures() {}

  /** Returns the fixtures. */
  static List<Fixture> all() {
    var version = starting(LocalDate.of(2021, 12, 31));
    return List.of(
        card(
            "A text that is the law on the day",
            LocalDate.of(2021, 12, 31),
            LocalDate.of(2022, 2, 14)),
        card(
            "The first day of the text that applies today",
            LocalDate.of(2026, 3, 22),
            LocalDate.of(2026, 3, 22)),
        card(
            "A day with an act that the text did not show yet",
            LocalDate.of(2016, 2, 29),
            LocalDate.of(2017, 6, 3)),
        card(
            "A day before the first text of the act",
            ReadingCard.before(
                HISTORY.of(AVSEC, Language.ENG),
                LocalDate.of(2015, 1, 1),
                Citing.cite(AVSEC),
                Citing.plain())),
        panel(
            "A text that the Publications Office did not send",
            FailureView.reading(
                AVSEC,
                version,
                new Text.Failed(Failure.UNAVAILABLE, "4bf92f35"),
                Language.ENG,
                SELF,
                inTheLanguage(AVSEC, Language.ENG, TODAY),
                Citing.plain())),
        panel(
            "A text that has a fault of the viewer, with a reference",
            FailureView.reading(
                AVSEC,
                version,
                new Text.Failed(Failure.ERROR, "4bf92f35"),
                Language.ENG,
                SELF,
                inTheLanguage(AVSEC, Language.ENG, TODAY),
                Citing.plain())),
        panel(
            "A text that is not in the language",
            FailureView.missing(
                AVSEC,
                version,
                Language.GLE,
                SELF,
                inTheLanguage(AVSEC, Language.GLE, TODAY),
                Citing.plain())),
        panel(
            "A day before the first text of the act",
            FailureView.before(
                AVSEC,
                LocalDate.of(2015, 1, 1),
                LocalDate.of(2026, 12, 4),
                Language.ENG,
                dates(AVSEC, null, LocalDate.of(2015, 1, 1)),
                Citing.plain().apply(AVSEC.id()))));
  }

  /**
   * Returns the versions of {@code act} in {@code language}, and the one that applies on {@code
   * today}, and the next, as a controller asks {@link TheVersions} for them.
   */
  static InTheLanguage inTheLanguage(Act act, Language language, LocalDate today) {
    var versions = CatalogueServices.get(TheVersions.class);
    var timeline = versions.in(act, language);
    return new InTheLanguage(
        timeline.orElse(null),
        timeline.flatMap(each -> versions.applicableOn(each, today)).orElse(null),
        timeline.flatMap(each -> versions.nextAfter(each, today)).orElse(null));
  }

  /**
   * Returns what the dates of {@code act} tell the page of {@code version} for the day {@code
   * asked}, as a controller asks {@link DatesOfAnAct} for them.
   */
  static WhatTheDatesTell dates(Act act, @Nullable Version version, LocalDate asked) {
    return PageDates.of(DATES, act, version, asked);
  }

  private static Version starting(LocalDate day) {
    return AVSEC.timeline().startingOn(day).orElseThrow();
  }

  /** The Reading card of the version that starts on {@code version}, for the day {@code asked}. */
  private static Fixture card(String name, LocalDate version, LocalDate asked) {
    return card(
        name,
        ReadingCard.of(
            HISTORY.of(AVSEC, Language.ENG),
            starting(version),
            asked,
            TODAY,
            List.of(),
            LAW.on(LAW.of(AVSEC, Language.ENG, Map.of()), asked),
            inTheLanguage(AVSEC, Language.ENG, TODAY),
            dates(AVSEC, starting(version), asked),
            Citing.cite(AVSEC),
            Citing.plain()));
  }

  private static Fixture card(String name, ReadingCard reading) {
    return new Fixture(
        "catalogue",
        "readingCard",
        name,
        Map.of("reading", reading),
        words -> ReadComponents.readingCard(words, reading));
  }

  private static Fixture panel(String name, FailureView failure) {
    return new Fixture(
        "catalogue",
        "failurePanel",
        name,
        Map.of("failure", failure),
        words -> ReadComponents.failurePanel(words, failure));
  }
}
