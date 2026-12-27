// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiDocsTesting;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ControllerTesting;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ComparisonApiDocsTesting;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.io.UnsupportedEncodingException;
import java.util.List;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Tests the page that documents the API, which puts together the sections that the modules give:
 * the catalogue's and the comparison's resources and problem types. The controller is
 * package-private, so the slice names {@link ApiDocsTesting}, which imports it.
 */
@Kind.ControllerIT(ApiDocsTesting.class)
@Import({ControllerTesting.class, ApiDocsTesting.class, ComparisonApiDocsTesting.class})
class ApiDocsControllerIT {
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
}
