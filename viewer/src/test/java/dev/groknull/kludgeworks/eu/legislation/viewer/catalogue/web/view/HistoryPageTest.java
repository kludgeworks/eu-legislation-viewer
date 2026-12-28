// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.HistoryComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

/**
 * Tests the History page of 2015/1998, as the English bundle says it. Today is 1 June 2021. The
 * versions and the dates are Cellar's, recorded.
 */
class HistoryPageTest {
  private static final TheHistory HISTORY = CatalogueServices.get(TheHistory.class);
  private static final TheLawOfAnAct LAW = CatalogueServices.get(TheLawOfAnAct.class);

  private static final Act AVSEC = RecordedActs.act(new ActIdentifier("32015R1998"));
  private static final LocalDate TODAY = LocalDate.of(2021, 6, 1);
  private static final Words WORDS = Words.in(Locale.UK);
  private static final String PAGE = "/eli/reg_impl/2015/1998/eng/history";

  @Test
  void listsTheAmendingActsOldestFirstWithTheStateOfEachOnToday() {
    var page = onADay(TODAY);
    var acts = acts(page);

    assertThat(WORDS.text(page.title())).isEqualTo("2015/1998 · history on 1 Jun 2021");
    assertThat(status(page))
        .startsWith(
            "On 1 June 2021. 2015/1998 applies. It applies from 1 February 2016 · Article 2 of"
                + " 2015/1998.");
    assertThat(acts.select(".cited").eachText())
        .hasSize(16)
        .startsWith("2015/2426", "2017/815", "2018/55", "2019/103", "2019/413")
        .endsWith("2026/449");
    assertThat(acts.select(".stands").eachText())
        .startsWith("Applies", "Applies", "Applies", "In force", "In force", "Not yet in force")
        .contains("Applies in part");
    assertThat(acts.select("tbody tr").get(3).select(".dates:not(.counts)").text())
        .isEqualTo(
            "Applies from more than one day: 1 February 2019 and 31 December 2021 · Article 2 of"
                + " 2019/103");
  }

  @Test
  void usesThePastTenseForADayInThePast() {
    var page = onADay(LocalDate.of(2020, 1, 1));
    var acts = acts(page);

    assertThat(status(page)).startsWith("On 1 January 2020. 2015/1998 applied.");
    assertThat(acts.select(".stands").eachText()).contains("Was in force");
    assertThat(acts.select("tbody a[href*=history]").eachAttr("href").getFirst())
        .isEqualTo("/eli/reg_impl/2015/1998/eng/history/32015R2426?on=2020-01-01");
  }

  @Test
  void listsTheAmendingActsBetweenTwoDaysAndOpensTheirComparison() {
    var page =
        (HistoryPage.BetweenTwoDays)
            HistoryPage.of(
                HISTORY.between(
                    HISTORY.of(AVSEC, Language.ENG).on(TODAY, TODAY),
                    LocalDate.of(2019, 1, 1),
                    LAW.of(AVSEC, Language.ENG, Map.of())),
                Citing.cite(AVSEC),
                Citing.plain());
    var days =
        Jsoup.parse(
            HistoryComponents.daysBetween(
                WORDS, page.first(), page.day(), page.said(), page.compare()));
    var acts = acts(page);

    assertThat(WORDS.text(page.title())).isEqualTo("2015/1998 · 1 Jan 2019 → 1 Jun 2021");
    assertThat(days.select(".said").text())
        .isEqualTo(
            "From 1 January 2019 to 1 June 2021. 5 amending acts changed 2015/1998 between these"
                + " days.");
    assertThat(days.select("a.button").attr("href"))
        .isEqualTo("/eli/reg_impl/2015/1998/eng/compare?from=2019-01-01&to=2021-06-01");
    assertThat(acts.select(".cited").eachText())
        .containsExactly("2019/103", "2020/111", "2020/910", "2019/413", "2021/255");
    assertThat(acts.select("thead th").get(1).text()).isEqualTo("State on 1 June 2021");
    assertThat(acts.select(".head a").text()).isEqualTo("Show all 16");
    assertThat(acts.select(".head a").attr("href")).isEqualTo(PAGE);
    assertThat(page.picker().from()).isEqualTo("2019-01-01");
    assertThat(page.picker().range()).isEqualTo(PAGE);
  }

  @Test
  void hasOneDayAndTheDaysWithAChangeForTheCalendar() {
    var picker = onADay(TODAY).picker();

    assertThat(picker.from()).isNull();
    assertThat(picker.single()).isEqualTo(PAGE);
    assertThat(picker.changes(WORDS))
        .startsWith("2016-02-29=2015/2426 applies from this day;")
        .contains(
            ";2021-12-31=A part of 2019/103 applies from this day|2019/1583 applies from this"
                + " day;")
        .endsWith(";2026-10-01=A part of 2026/449 applies from this day");
  }

  private static HistoryPage.OnADay onADay(LocalDate day) {
    return (HistoryPage.OnADay)
        HistoryPage.of(
            HISTORY.of(AVSEC, Language.ENG).on(day, TODAY), Citing.cite(AVSEC), Citing.plain());
  }

  private static String status(HistoryPage.OnADay page) {
    return Jsoup.parse(HistoryComponents.actStatus(WORDS, page.day(), page.state(), page.read()))
        .text();
  }

  private static Document acts(HistoryPage page) {
    return Jsoup.parse(HistoryComponents.amendingActs(WORDS, page));
  }
}
