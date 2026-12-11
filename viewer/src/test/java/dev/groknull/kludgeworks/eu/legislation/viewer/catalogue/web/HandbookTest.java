// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HandbookContents;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.SampleFrames;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Theme;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.util.List;
import java.util.Locale;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

/**
 * Tests the frame of a page of reference ({@code Handbook}, {@code HandbookContents}): the contents
 * beside the page, and the page in a column of reading width. The title of a resource is data: the
 * documentation of the API gives it, in English.
 */
class HandbookTest {
  private static final Words WORDS = Words.in(Locale.UK);
  private static final List<HandbookContents.Resource> RESOURCES =
      List.of(
          new HandbookContents.Resource("search", "Search"),
          new HandbookContents.Resource("history", "History"));
  private static final List<String> PROBLEMS = List.of("text-failed");

  /** On the About page, a link to the About page is only its anchor. */
  @Test
  void linksToTheSectionsOfTheAboutPageByTheirAnchors() {
    var html =
        HandbookViewFixtures.handbookContents(WORDS, HandbookContents.ofAbout(RESOURCES, PROBLEMS));
    var contents = Jsoup.parseBodyFragment(html).expectFirst("nav.handbook-contents");

    assertThat(html).startsWith("<nav ").doesNotContain("<!--");
    assertThat(contents.attr("aria-label")).isEqualTo("Contents");
    assertThat(contents.select("h2.group").eachText()).containsExactly("About", "API");
    assertThat(contents.select("a.entry").eachAttr("href"))
        .containsExactly(
            "#what",
            "#privacy",
            "#build",
            "/api/docs#conventions",
            "/api/docs#resources",
            "/api/docs#search",
            "/api/docs#history",
            "/api/docs#problems",
            "/api/docs#text-failed");
    assertThat(contents.select("li.holder > ul.list.sub a").eachText())
        .containsExactly("Search", "History", "text-failed");
    assertThat(contents.select("ul.terms a").eachText()).containsExactly("text-failed");
  }

  /** On the documentation of the API, a link to that page is only its anchor. */
  @Test
  void linksToTheSectionsOfTheApiByTheirAnchors() {
    var contents =
        Jsoup.parseBodyFragment(
            HandbookViewFixtures.handbookContents(
                WORDS, HandbookContents.ofDocs(RESOURCES, PROBLEMS)));

    assertThat(contents.select("a.entry").eachAttr("href"))
        .containsExactly(
            "/about#what",
            "/about#privacy",
            "/about#build",
            "#conventions",
            "#resources",
            "#search",
            "#history",
            "#problems",
            "#text-failed");
  }

  /** The contents stay in view beside the page, and the page is the article. */
  @Test
  void putsTheContentsBesideThePage() {
    var frame = SampleFrames.of(Theme.DARK, "/about", null, WORDS);
    var page =
        Jsoup.parse(
            HandbookViewFixtures.handbook(
                frame, WORDS.text("about.title"), HandbookContents.ofDocs(RESOURCES, PROBLEMS)));

    assertThat(page.title()).isEqualTo("About · Amendment viewer");
    assertThat(page.select("main > div.handbook-page > *").eachAttr("class"))
        .containsExactly("beside", "reference");
    assertThat(page.select("div.handbook-page > page-contents.beside > nav.handbook-contents"))
        .hasSize(1);
    assertThat(page.select("div.handbook-page > article.reference > p").text())
        .isEqualTo("A < B & C");
  }
}
