// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ResourceType;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.HomeComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.util.List;
import java.util.Locale;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class HomePageTest {
  private static final Words WORDS = Words.in(Locale.UK);

  @Test
  void splitsATitleAfterItsDateWhoseSpacesDontBreak() {
    // This is the title as Cellar has it, with a no-break space between the day and the month.
    var match =
        new Searches.Match(
            new ActIdentifier("32021D2147"),
            new Eli("dec/2021/2147"),
            new ResourceType("DEC"),
            "Commission Decision (EU) 2021/2147 of 3 December 2021 on the approval of civil"
                + " aviation security equipment with ‘EU Stamp’ marking (Text with EEA relevance)",
            true,
            List.of());

    var page =
        HomePage.found(
            "aviation security",
            Searches.Kind.ALL,
            1,
            20,
            new Searches.Found(List.of(match), false),
            Citing.number());

    assertThat(page).isInstanceOf(HomePage.Results.class);
    var row = ((HomePage.Results) page).rows().getFirst();
    assertThat(row.head()).isEqualTo("Commission Decision (EU) 2021/2147 of 3\u00a0December 2021");
    assertThat(row.rest())
        .isEqualTo(
            "on the approval of civil aviation security equipment with ‘EU Stamp’ marking (Text"
                + " with EEA relevance)");
    assertThat(WORDS.text(row.kind())).isEqualTo("Decision");
    assertThat(row.href()).isEqualTo("/eli/dec/2021/2147/eng");
  }

  @Test
  void namesTheKindOfAnActFromItsResourceTypeElseFromItsCelexNumber() {
    assertThat(kind("32015R1998", "REG_IMPL", List.of())).isEqualTo("Implementing Regulation");
    assertThat(kind("32002D0584", "DEC_ENTSCHEID", List.of())).isEqualTo("Decision");
    assertThat(kind("32003H0361", "RECO", List.of())).isEqualTo("RECO");
    assertThat(kind("32013L0036", null, List.of())).isEqualTo("Directive");
    assertThat(
            kind(
                "32026R0449",
                "REG_IMPL",
                List.of(new Searches.Amends(new ActIdentifier("32015R1998"), null))))
        .isEqualTo("Amending act");
  }

  @Test
  void hasTheFindAnActBoxAndNoResultsBeforeASearch() {
    var page = Jsoup.parse(HomeComponents.homePage(WORDS, HomePage.empty()));

    assertThat(page.select("form.find-act input[name=q]").attr("placeholder"))
        .isEqualTo("Title words, CELEX number or ELI");
    assertThat(page.select(".search-results")).isEmpty();
    assertThat(page.select(".about .topic").eachText())
        .containsExactly("What this is", "What it adds", "What it is not");
    assertThat(page.select(".home-page h1").text())
        .isEqualTo("Read EU legislation as it was on a day that you choose, and see what changed");
    assertThat(page.select(".home-page .foot a").eachAttr("href"))
        .containsExactly(
            "/about",
            "/about#privacy",
            "/api/docs",
            "https://github.com/kludgeworks/eu-legislation-viewer/issues");
  }

  @Test
  void listsTheActsWithTheWordsInTheirTitle() {
    var read = "/eli/reg_impl/2015/1998/eng";
    var page =
        Jsoup.parse(
            HomeComponents.homePage(
                WORDS,
                HomePage.found(
                    "Aviation security",
                    Searches.Kind.ALL,
                    1,
                    20,
                    new Searches.Found(List.of(HomeFixtures.ACT, HomeFixtures.AMENDING), false),
                    Citing.number())));

    assertThat(page.select(".search-results .heading").text())
        .isEqualTo("Acts matching “Aviation security”");
    assertThat(page.select(".result .celex").stream().map(Element::ownText))
        .containsExactly("32015R1998", "32026R0449");
    var act = page.select(".result .act").getFirst();
    assertThat(act.select("a").getFirst().text())
        .isEqualTo("Commission Implementing Regulation (EU) 2015/1998 of 5 November 2015");
    assertThat(act.select("a").eachAttr("href")).containsOnly(read);
    assertThat(act.select("a.to").text()).isEqualTo("Open this act →");
    var amending = page.select(".result .act").get(1);
    assertThat(amending.select("a.to").text()).isEqualTo("What it changed in 2015/1998 →");
    assertThat(amending.select("a.to").attr("href")).isEqualTo("%s/history/32026R0449", read);
    assertThat(page.select(".filters a").eachText())
        .containsExactly("All", "Regulations", "Directives", "Decisions", "Amending acts");
    assertThat(page.select(".filters a[aria-current=page]").text()).isEqualTo("All");
    assertThat(page.select(".filters a").get(4).attr("href"))
        .isEqualTo("/?q=Aviation+security&type=amending");
    assertThat(page.select(".more").text()).isEqualTo("Acts 1–2, closest match first");
  }

  private static String kind(String celex, @Nullable String type, List<Searches.Amends> amends) {
    var match =
        new Searches.Match(
            new ActIdentifier(celex),
            null,
            type == null ? null : new ResourceType(type),
            "A title",
            true,
            amends);
    var page =
        (HomePage.Results)
            HomePage.found(
                "title",
                Searches.Kind.ALL,
                1,
                20,
                new Searches.Found(List.of(match), false),
                Citing.number());
    return WORDS.text(page.rows().getFirst().kind());
  }
}
