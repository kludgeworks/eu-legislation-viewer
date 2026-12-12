// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AboutView;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ApiDocsView;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.FindView;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HandbookContents;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ComposeViews;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.RecordedApiExamples;
import java.net.URI;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

/**
 * Checks the Kotlin views of the catalogue with their fixtures: each component has a fixture, and
 * each word that a fixture shows comes from the bundle ({@link ComposeViews}). The titles of the
 * resources and the names of the problem types are data: the sections give them, in English.
 */
@NullMarked
class ComposeViewsTest {
  private static final List<ApiDocSection> SECTIONS = CatalogueApiDocSections.getApiDocSections();
  private static final List<HandbookContents.Resource> RESOURCES =
      SECTIONS.stream()
          .filter(section -> section.getKind() == ApiDocSection.Kind.RESOURCE)
          .map(section -> new HandbookContents.Resource(section.getId(), section.getTitle()))
          .toList();
  private static final List<String> PROBLEMS =
      SECTIONS.stream()
          .filter(section -> section.getKind() == ApiDocSection.Kind.PROBLEM)
          .map(ApiDocSection::getId)
          .toList();

  /** 185/2010, which a regulation and a decision have: two acts that a search finds. */
  private static final FindView.Matches MATCHES =
      new FindView.Matches(
          List.of(
              new FindView.Entry(
                  "185/2010",
                  "Commission Regulation (EU) No 185/2010 of 4 March 2010 laying down detailed"
                      + " measures for the implementation of the common basic standards on aviation"
                      + " security (Text with EEA relevance)",
                  "/eli/reg/2010/185/eng",
                  URI.create("https://eur-lex.europa.eu/eli/reg/2010/185/oj/eng")),
              new FindView.Entry(
                  "2010/185",
                  "2010/185/CFSP: Political and Security Committee Decision Atalanta/2/2010 of 23"
                      + " March 2010 on the appointment of an EU Force Commander for the European"
                      + " Union military operation to contribute to the deterrence, prevention and"
                      + " repression of acts of piracy and armed robbery off the Somalia coast"
                      + " (Atalanta)",
                  "/eli/dec/2010/185/eng",
                  URI.create("https://eur-lex.europa.eu/eli/dec/2010/185/oj/eng"))),
          "/?q=185/2010&page=2");

  /** An agreement that has no ELI, so the viewer has no page for it. */
  private static final FindView.Entry NO_ELI =
      new FindView.Entry(
          null,
          "Agreement in the form of an Exchange of Letters concerning the provisional application"
              + " of the Agreement on Trade, Development and Cooperation between the European"
              + " Community and its Member States, of the one part, and the Republic of South"
              + " Africa, of the other part",
          null,
          URI.create("https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:21999A1204(01)"));

  private static final ComposeViews VIEWS =
      ComposeViews.of(
          ComposeViewsTest.class,
          AboutView.of("1.2.3", RESOURCES, PROBLEMS),
          new ApiDocsView(
              HandbookContents.ofDocs(RESOURCES, PROBLEMS),
              RecordedApiExamples.all(),
              new ApiDocsView.Scripts(
                  "/webjars/highlight.min.js", "/webjars/http.min.js", "/js/examples.js")),
          FindView.empty(),
          new FindView("2015/1999", new FindView.NotFound()),
          new FindView("32026R9999", new FindView.NotAnswered()),
          new FindView("21999A1204(01)", new FindView.NoPage(NO_ELI)),
          new FindView("185/2010", MATCHES),
          new FindView(
              "agreement south africa",
              new FindView.Matches(List.of(NO_ELI, MATCHES.acts().getFirst()), null)));

  @Test
  void eachComponentHasAFixture() {
    assertThat(VIEWS.componentsWithoutFixture()).as("components that no fixture renders").isEmpty();
  }

  @Test
  void eachWordOfAFixtureIsFromTheBundle() {
    assertThat(VIEWS.wordsNotFromTheBundle()).as("words that a view writes as a literal").isEmpty();
  }
}
