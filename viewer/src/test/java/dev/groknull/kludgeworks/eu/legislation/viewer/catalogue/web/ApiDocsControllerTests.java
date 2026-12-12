// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.UnsupportedEncodingException;
import java.util.List;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Tests the page that documents the API, which puts together the sections that the modules give:
 * the catalogue's and the comparison's resources and problem types.
 */
@WebMvcTest(ApiDocsController.class)
@Import({ControllerTesting.class, ApiDocsTesting.class})
class ApiDocsControllerTests {
  @Autowired MockMvcTester mvc;

  private Document page;

  @BeforeEach
  void page() throws UnsupportedEncodingException {
    var result = mvc.get().uri("/api/docs").exchange();
    assertThat(result).hasStatusOk();
    page = Jsoup.parse(result.getResponse().getContentAsString());
  }

  @Test
  void showsEveryResourceOfEveryModuleInTheOrderOfItsName() {
    assertThat(page.select("#resources > section").eachAttr("id"))
        .containsExactly(
            "root",
            "search",
            "act",
            "version",
            "on",
            "history",
            "amendments",
            "text",
            "outline",
            "occurrence",
            "preparation",
            "comparison",
            "difference");
    assertThat(page.select("#resources > section > h3").eachText())
        .startsWith("Root", "Search", "Act", "Version", "The law on a day");
    assertThat(page.select("#root figcaption").text())
        .contains("GET /api/acts?celex=32015R1998", "303");
  }

  @Test
  void listsEveryResourceInTheContentsByItsAnchor() {
    assertThat(page.select("nav a[href=#resources] + ul a").eachAttr("href"))
        .containsExactlyElementsOf(
            page.select("#resources > section").eachAttr("id").stream()
                .map(id -> "#" + id)
                .toList());
    assertThat(page.select("nav a[href=/about#what]").text()).isEqualTo("What this is");
  }

  @Test
  void hasAnAnchorInTheResourcesForEveryRelationOfEveryModule() {
    assertThat(
            List.of(
                "act",
                "act-by-celex",
                "act-by-eli",
                "amendments",
                "comparisons",
                "difference",
                "events",
                "history",
                "on",
                "outline",
                "preparation",
                "retry",
                "search",
                "text",
                "occurrence",
                "version"))
        .allSatisfy(
            relation -> assertThat(page.select("#resources #" + relation)).as(relation).hasSize(1));
    assertThat(page.select("#act-by-eli").text()).isEqualTo("av:act-by-eli");
    assertThat(page.select("#act-by-eli + dd").text()).contains("ELI");
  }

  @Test
  void showsEveryProblemTypeWithItsNameAsItsAnchor() {
    assertThat(page.select("#problems section").eachAttr("id"))
        .containsExactly("before-first-version", "text-failed");
    assertThat(page.select("#before-first-version figcaption").text())
        .contains("/on/1999-01-01", "404");
    assertThat(page.select("#before-first-version dt").eachText()).contains("firstVersion");
  }

  @Test
  void showsTheEventsOfAPreparationWhereItTellsHowToWait() {
    assertThat(page.select("#waiting + dd figcaption").text()).contains("/events");
  }

  @Test
  void listsEveryProblemTypeInTheContents() {
    assertThat(page.select("nav a[href=#text-failed]").text()).isEqualTo("text-failed");
  }

  /**
   * A link of a section to a part of the page leads to one element on the page: for example {@code
   * #act}, {@code #waiting} or {@code #comparisons}. A section of one module can link to a part
   * that another module writes.
   */
  @Test
  void hasTheAnchorOfEachLinkWithinThePage() {
    var anchors = page.select("article.reference a[href^=#]").eachAttr("href");

    assertThat(anchors).contains("#act", "#waiting", "#comparisons", "#text-failed");
    assertThat(anchors.stream().distinct())
        .allSatisfy(anchor ->
            assertThat(page.select("article.reference [id=" + anchor.substring(1) + "]"))
                .as(anchor)
                .hasSize(1));
  }

  /** The page is a whole document in UTF-8, with its title and no comment. */
  @Test
  void writesAWholeDocument() throws UnsupportedEncodingException {
    var result = mvc.get().uri("/api/docs").exchange();

    assertThat(result).hasStatusOk().hasContentType("text/html;charset=UTF-8");
    var html = result.getResponse().getContentAsString();
    assertThat(html).startsWith("<!doctype html><html").doesNotContain("<!--");
    assertThat(page.title()).isEqualTo("API · Amendment viewer");
  }

  @Test
  void linksItsStylesheetAndScriptsByTheirContent() {
    var assets =
        page.head().select("link[rel=stylesheet], script[src]").stream()
            .map(asset -> asset.hasAttr("src") ? asset.attr("src") : asset.attr("href"))
            .toList();
    assertThat(assets)
        .hasSize(13)
        .allSatisfy(asset -> {
          assertThat(asset).matches(".*-[0-9a-f]{32}\\.(css|js)");
          assertThat(mvc.get().uri(asset)).hasStatusOk();
        });
  }

  /**
   * The scripts of the examples are in the content, so that a boosted swap of the content keeps
   * them. The module of the examples has the hash of its content; highlight.js has its version.
   */
  @Test
  void linksTheScriptsOfTheExamplesInTheContent() {
    var scripts = page.select("article.reference > script[src]").eachAttr("src");

    assertThat(scripts)
        .hasSize(3)
        .allSatisfy(script -> assertThat(mvc.get().uri(script)).hasStatusOk());
    assertThat(scripts.getLast()).matches("/js/examples-[0-9a-f]{32}\\.js");
  }
}
