// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AboutView;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ApiResourceView;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ApiTermView;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ComposeViews;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

/**
 * Checks the Kotlin views of the catalogue with their fixtures: each component has a fixture, and
 * each word that a fixture shows comes from the bundle ({@link ComposeViews}).
 */
@NullMarked
class ComposeViewsTest {
  private static final ComposeViews VIEWS =
      ComposeViews.of(
          ComposeViewsTest.class,
          AboutView.of(
              "1.2.3",
              List.of(new ApiResourceView("search", "Search", output -> {})),
              List.of(new ApiTermView("text-failed", output -> {}))));

  @Test
  void eachComponentHasAFixture() {
    assertThat(VIEWS.componentsWithoutFixture()).as("components that no fixture renders").isEmpty();
  }

  @Test
  void eachWordOfAFixtureIsFromTheBundle() {
    assertThat(VIEWS.wordsNotFromTheBundle()).as("words that a view writes as a literal").isEmpty();
  }
}
