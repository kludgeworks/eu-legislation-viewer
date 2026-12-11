// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ApiDocsView;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HandbookContents;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleFixtures;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.RecordedApiExamples;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Rendering;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.SampleFrames;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Theme;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests the documentation of the API with the catalogue's sections, on the recorded examples. The
 * page puts each section where its kind and its order put it, with its anchor and its title, and
 * writes what the section writes, unchanged.
 */
class ApiDocsTest {
  private static final Words WORDS = Words.in(Locale.UK);
  private static final ApiExamples EXAMPLES = RecordedApiExamples.all();
  private static final List<ApiDocSection> SECTIONS = CatalogueApiDocSections.getApiDocSections();
  private static final List<ApiDocSection> RESOURCES = ofKind(ApiDocSection.Kind.RESOURCE);
  private static final List<ApiDocSection> PROBLEMS = ofKind(ApiDocSection.Kind.PROBLEM);
  private static final ApiDocsView.Scripts SCRIPTS =
      new ApiDocsView.Scripts("/highlight-1.js", "/http-2.js", "/js/examples-3.js");

  private static final String HTML = page();
  private static final Document PAGE = Jsoup.parse(HTML);

  @Test
  void writesAWholeDocumentWithItsTitle() {
    assertThat(HTML).startsWith("<!doctype html><html").doesNotContain("<!--");
    assertThat(PAGE.title()).isEqualTo("API · Amendment viewer");
    assertThat(PAGE.select("article.reference h1.title").text()).isEqualTo("API");
  }

  @Test
  void showsEachResourceOnceInItsOrderWithItsAnchorAndTitle() {
    assertThat(PAGE.select("#resources > section").eachAttr("id"))
        .containsExactlyElementsOf(RESOURCES.stream().map(ApiDocSection::getId).toList());
    assertThat(PAGE.select("#resources > section > h3.resource").eachText())
        .containsExactlyElementsOf(RESOURCES.stream().map(ApiDocSection::getTitle).toList());
  }

  @Test
  void showsEachProblemTypeOnceInItsOrderWithItsNameAsAnchorAndTitle() {
    assertThat(PAGE.select("#problems > section").eachAttr("id"))
        .containsExactlyElementsOf(PROBLEMS.stream().map(ApiDocSection::getId).toList());
    assertThat(PAGE.select("#problems > section > h3.resource.mono").eachText())
        .containsExactlyElementsOf(PROBLEMS.stream().map(ApiDocSection::getId).toList());
  }

  /** The page writes the content of a section as the section writes it alone. */
  @ParameterizedTest
  @MethodSource("sections")
  void writesWhatEachSectionWrites(ApiDocSection section) {
    var heading = "<h3 class=\"%s\">%s</h3>";
    var kind = section.getKind() == ApiDocSection.Kind.PROBLEM ? "resource mono" : "resource";

    assertThat(HTML)
        .containsOnlyOnce(
            "<section id=\""
                + section.getId()
                + "\">"
                + heading.formatted(kind, section.getTitle())
                + Rendering.prose(WORDS, section, EXAMPLES)
                + "</section>");
  }

  @Test
  void writesTheProseOfThePageBeforeTheResources() {
    assertThat(
            PAGE.select("div.api-docs > *").stream()
                .map(part -> part.normalName() + (part.id().isEmpty() ? "" : "#" + part.id()))
                .toList())
        .containsExactly("h1", "p", "section#conventions", "section#resources", "section#problems");
    assertThat(PAGE.select("div.api-docs > p.lead").text()).startsWith("The API gives the text");
    assertThat(PAGE.select("#conventions dt.term").eachText())
        .containsExactly(
            "Links", "Format", "Versions", "Schemas", "Waiting", "Errors", "Caching", "Changes");
    assertThat(PAGE.select("#resources > p").text()).startsWith("The examples are answers");
    Stream.of(
            ApiDocLeadKt.getApiDocLead(),
            ApiDocConventionsKt.getApiDocConventions(),
            ApiDocLeadKt.getApiDocExamplesNote())
        .forEach(
            prose -> assertThat(HTML).containsOnlyOnce(Rendering.prose(WORDS, prose, EXAMPLES)));
  }

  /** The contents beside the page link to each part of the page by an anchor that is on it. */
  @Test
  void linksTheContentsToEachSection() {
    var anchors = PAGE.select("nav.handbook-contents a[href^=#]").eachAttr("href");

    assertThat(anchors)
        .contains("#conventions", "#resources", "#problems")
        .containsAll(SECTIONS.stream().map(section -> "#" + section.getId()).toList())
        .allSatisfy(anchor ->
            assertThat(PAGE.select("article.reference [id=" + anchor.substring(1) + "]"))
                .as(anchor)
                .hasSize(1));
  }

  /**
   * The scripts of the examples are in the content, not in the head, so that a boosted swap of the
   * content keeps them.
   */
  @Test
  void writesTheScriptsOfTheExamplesInTheContent() {
    assertThat(PAGE.select("article.reference > script").eachAttr("src"))
        .containsExactly(SCRIPTS.highlight(), SCRIPTS.highlightHttp(), SCRIPTS.examples());
    assertThat(PAGE.select("article.reference > script[defer]")).hasSize(2);
    assertThat(PAGE.select("article.reference > script[type=module]").attr("src"))
        .isEqualTo(SCRIPTS.examples());
    assertThat(PAGE.head().select("script[src*=examples]")).isEmpty();
  }

  @Test
  void showsHowToWaitWithTheEventsOfAPreparation() {
    assertThat(HTML)
        .containsOnlyOnce(ApiExampleFixtures.apiExample(WORDS, EXAMPLES.of("act/events")));
    assertThat(PAGE.select("#waiting + dd figure.api-example figcaption").text())
        .contains("/events");
  }

  @Test
  void writesTheRootWithTheExampleOfALookup() {
    var root = ApiDocSectionFixtures.rootSection(WORDS, EXAMPLES);

    assertThat(root)
        .startsWith("<p>The start of the API, <span class=\"mono\">/api</span>.")
        .contains("For example, <span class=\"mono\">32015R1998</span>")
        .endsWith(ApiExampleFixtures.apiExample(WORDS, EXAMPLES.of("act/lookup")));
  }

  private static Stream<Arguments> sections() {
    return SECTIONS.stream().map(section -> Arguments.argumentSet(section.getId(), section));
  }

  private static List<ApiDocSection> ofKind(ApiDocSection.Kind kind) {
    return SECTIONS.stream().filter(section -> section.getKind() == kind).toList();
  }

  private static String page() {
    var frame = SampleFrames.of(Theme.LIGHT, "/api/docs", null, WORDS);
    var view =
        new ApiDocsView(
            HandbookContents.ofDocs(
                RESOURCES.stream()
                    .map(section ->
                        new HandbookContents.Resource(section.getId(), section.getTitle()))
                    .toList(),
                PROBLEMS.stream().map(ApiDocSection::getId).toList()),
            EXAMPLES,
            SCRIPTS);
    return HandbookViewFixtures.apiDocsPage(frame, view);
  }
}
