// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.HistoryComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The fixtures of the components of the History page. Most of them are the history of a real act on
 * a real day, from the recorded answers of Cellar ({@link RecordedActs}). Thus a fixture shows what
 * a reader sees. Today is 1 June 2026 for each of them.
 */
final class HistoryFixtures {
  private static final TheHistory HISTORY = CatalogueServices.get(TheHistory.class);

  private static final LocalDate TODAY = LocalDate.of(2026, 6, 1);
  private static final String EUR_LEX = "https://eur-lex.europa.eu/eli/reg/2018/1862/oj";

  private HistoryFixtures() {}

  /** Returns the fixtures. */
  static List<Fixture> all() {
    var fixtures = new ArrayList<Fixture>();
    fixtures.add(status("An act that applies", "32015R1998", LocalDate.of(2026, 6, 1)));
    fixtures.add(status("An act that applied in part", "32018R1862", LocalDate.of(2022, 8, 1)));
    fixtures.add(
        status("An act that was not in force yet", "32015R1998", LocalDate.of(2015, 11, 1)));
    fixtures.add(
        status(
            "An act that was in force and did not apply yet",
            "32016R0679",
            LocalDate.of(2017, 1, 1)));
    fixtures.add(
        status("An act that is no longer in force", "32010R0185", LocalDate.of(2026, 6, 1)));
    fixtures.add(status("A directive", "32013L0036", LocalDate.of(2020, 12, 29)));

    var some = onADay("32018R1862", LocalDate.of(2022, 8, 1));
    var many = onADay("32015R1998", LocalDate.of(2021, 6, 1));
    fixtures.add(acts("Amending acts with a change that did not apply yet", some));
    fixtures.add(acts("Amending acts, some not in force yet", many));
    fixtures.add(acts("Amending acts between two days", between(many, many.rows().subList(1, 3))));
    fixtures.add(acts("No amending act between two days", between(many, List.of())));
    fixtures.add(
        acts(
            "An act that no act changed",
            new HistoryPage.OnADay(
                many.title(),
                many.day(),
                many.picker(),
                null,
                many.state(),
                many.read(),
                List.of(),
                0,
                List.of())));

    fixtures.add(
        days("Two days with amending acts between them", message(2), "/compare?from=2019-01-01"));
    fixtures.add(days("Two days with no amending act between them", message(0), "/compare"));
    fixtures.add(
        days(
            "Two days, and the act has no text on the first day",
            Message.of("history.between.noText")
                .with("cited", "2015/1998")
                .with("first", LocalDate.of(2015, 1, 1)),
            null));

    var journal = new Publication.Journal("L", null, 127, LocalDate.of(2018, 5, 23));
    fixtures.add(
        corrigenda(
            "Corrigenda with and without their places",
            List.of(
                new HistoryPage.Corrigendum(
                    "Corrigendum 2 to 2016/679",
                    journal,
                    EUR_LEX,
                    List.of("Article 37(1)", "Article 41(2)")),
                new HistoryPage.Corrigendum(
                    "Corrigendum 1 to 2016/679", null, EUR_LEX, List.of()))));
    var real = onADay("32016R0679", LocalDate.of(2026, 6, 1)).corrigenda();
    if (!real.isEmpty()) {
      fixtures.add(corrigenda("The corrigenda of 2016/679", real));
    }

    fixtures.add(link("A link with the Official Journal reference", journal));
    fixtures.add(link("A link for an act without a reference", null));
    return fixtures;
  }

  private static HistoryPage.OnADay onADay(String celex, LocalDate day) {
    var act = RecordedActs.act(new ActIdentifier(celex));
    var page =
        HistoryPage.of(
            HISTORY.of(act, Language.ENG).on(day, TODAY), Citing.cite(act), Citing.plain());
    if (page instanceof HistoryPage.OnADay onADay) {
      return onADay;
    }
    throw new IllegalStateException("The history of one day is not of two days");
  }

  private static HistoryPage between(HistoryPage.OnADay page, List<HistoryPage.Row> rows) {
    return new HistoryPage.BetweenTwoDays(
        page.title(),
        page.day(),
        page.day().minusYears(2),
        page.picker(),
        "/history",
        message(rows.size()),
        "/compare",
        "/history?on=" + page.day(),
        rows,
        page.all(),
        List.of());
  }

  private static Message message(int acts) {
    return Message.of("history.between.acts").with("count", acts).with("cited", "2015/1998");
  }

  private static Fixture status(String name, String celex, LocalDate day) {
    var page = onADay(celex, day);
    return new Fixture(
        "catalogue",
        "actStatus",
        name,
        Map.of("day", page.day(), "state", page.state(), "read", page.read()),
        words -> HistoryComponents.actStatus(words, page.day(), page.state(), page.read()));
  }

  private static Fixture acts(String name, HistoryPage page) {
    return new Fixture(
        "catalogue",
        "amendingActs",
        name,
        Map.of("page", page),
        words -> HistoryComponents.amendingActs(words, page));
  }

  private static Fixture days(String name, Message said, @Nullable String compare) {
    var first = LocalDate.of(2019, 1, 1);
    var day = LocalDate.of(2021, 6, 1);
    var input = new HashMap<String, @Nullable Object>();
    input.put("first", first);
    input.put("day", day);
    input.put("said", said);
    input.put("compare", compare);
    return new Fixture(
        "catalogue",
        "daysBetween",
        name,
        input,
        words -> HistoryComponents.daysBetween(words, first, day, said, compare));
  }

  private static Fixture corrigenda(String name, List<HistoryPage.Corrigendum> corrigenda) {
    return new Fixture(
        "catalogue",
        "corrigenda",
        name,
        Map.of("corrigenda", corrigenda),
        words -> HistoryComponents.corrigenda(words, corrigenda));
  }

  private static Fixture link(String name, Publication.@Nullable Journal journal) {
    var input = new HashMap<String, @Nullable Object>();
    input.put("href", EUR_LEX);
    input.put("journal", journal);
    return new Fixture(
        "catalogue",
        "journalLink",
        name,
        input,
        words -> HistoryComponents.journalLink(words, EUR_LEX, journal));
  }
}
