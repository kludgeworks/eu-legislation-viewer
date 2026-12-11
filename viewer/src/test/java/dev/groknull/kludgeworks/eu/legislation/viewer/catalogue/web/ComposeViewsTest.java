// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AboutView;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ApiDocsView;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HandbookContents;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ComposeViews;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.RecordedApiExamples;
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

  private static final ComposeViews VIEWS =
      ComposeViews.of(
          ComposeViewsTest.class,
          AboutView.of("1.2.3", RESOURCES, PROBLEMS),
          new ApiDocsView(
              HandbookContents.ofDocs(RESOURCES, PROBLEMS),
              RecordedApiExamples.all(),
              new ApiDocsView.Scripts(
                  "/webjars/highlight.min.js", "/webjars/http.min.js", "/js/examples.js")));

  @Test
  void eachComponentHasAFixture() {
    assertThat(VIEWS.componentsWithoutFixture()).as("components that no fixture renders").isEmpty();
  }

  @Test
  void eachWordOfAFixtureIsFromTheBundle() {
    assertThat(VIEWS.wordsNotFromTheBundle()).as("words that a view writes as a literal").isEmpty();
  }
}
