// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.AmendingComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

/**
 * Tests the page of one amending act, as the English bundle says it, on the day of the page. No
 * text is built. The acts are Cellar's, recorded.
 */
class AmendingPageTest {
  private static final TheHistory HISTORY = CatalogueServices.get(TheHistory.class);
  private static final Words WORDS = Words.in(Locale.UK);

  @Test
  void showsTheGroupsOfAnAmendingActAndWarnsOfTheChangesThatDoNotApplyYet() {
    var page = page("32018R1862", "32022R1190", LocalDate.of(2022, 8, 1));
    var groups = Jsoup.parse(AmendingComponents.changeGroups(WORDS, page.groups()));
    var sequences = sequences(page);

    assertThat(WORDS.text(page.heading())).isEqualTo("What 2022/1190 changed in 2018/1862");
    assertThat(status(page).text())
        .startsWith("On 1 August 2022. 2022/1190 applies in part. It changed 19 provisions.");
    assertThat(groups.select(".group").eachText())
        .containsExactly(
            "All changes19",
            "Applies from 1 August 20221",
            "Does not apply yet, from 15 October 202618");
    assertThat(groups.select(".group[data-tone=unknown]")).isEmpty();
    assertThat(groups.select(".group[data-tone=warn]")).hasSize(1);
    assertThat(sequences.select(".change-sequence .statement").eachText())
        .containsExactly(
            "Applies from 1 August 2022 · Article 2 of 2022/1190. 1 provision",
            "Does not apply yet. Applies from 15 October 2026 · Article 2 of 2022/1190. 18"
                + " provisions");
    assertThat(sequences.select(".change-sequence.warn .place").eachText())
        .hasSize(18)
        .contains("article 3 point 8", "article 20 paragraph 1");
    assertThat(sequences.select(".change-sequence:not(.warn) .place").eachText())
        .containsExactly("article 79 paragraph 7");
    assertThat(sequences.select("details.wording")).isEmpty();
  }

  @Test
  void linksTheArticleThatSetsTheDayAndShowsNoGroupsWhereTheChangesAreInOne() {
    var page = page("32015R1998", "32019R0413", LocalDate.of(2021, 6, 1));
    var status = status(page);

    assertThat(status.text()).contains("Article 3 of 2019/413 sets the day from which it applies.");
    assertThat(status.select("a[rel=external]").text()).startsWith("Read Article 3");
    assertThat(status.select("a[rel=external]").attr("href")).endsWith("#art_3");
    assertThat(page.groups()).isEmpty();
    assertThat(sequences(page).select(".change-sequence .statement")).isEmpty();
    // The page takes one day only.
    assertThat(page.picker().range()).isNull();
  }

  private static AmendingPage page(String celex, String amending, LocalDate day) {
    var act = RecordedActs.act(new ActIdentifier(celex));
    var id = new ActIdentifier(amending);
    return AmendingPage.of(
        HISTORY.amendingHistory(act, id, Language.ENG, day, day, Map.of()),
        null,
        Citing.title(act, id, Language.ENG),
        Citing.cite(act),
        Citing.plain());
  }

  private static Document status(AmendingPage page) {
    return Jsoup.parse(
        AmendingComponents.amendingStatus(WORDS, page.day(), page.state(), page.clause()));
  }

  private static Document sequences(AmendingPage page) {
    return Jsoup.parse(
        page.sequences().stream()
            .map(sequence -> AmendingComponents.changeSequence(WORDS, sequence, page.open()))
            .collect(Collectors.joining()));
  }
}
