// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.HandbookComponents;
import java.util.List;
import java.util.Map;

/**
 * The fixtures of the contents beside a page of reference, with two resources of the API. The title
 * of a resource is data: the documentation of the API gives it, in English.
 */
final class HandbookFixtures {
  private static final List<ApiResourceView> RESOURCES =
      List.of(new ApiResourceView("search", "Search"), new ApiResourceView("history", "History"));
  private static final List<ApiTermView> PROBLEMS = List.of(new ApiTermView("text-failed"));

  private HandbookFixtures() {}

  /** Returns the fixtures. */
  static List<Fixture> all() {
    return List.of(
        contents(
            "The contents beside the About page", HandbookContents.ofAbout(RESOURCES, PROBLEMS)),
        contents(
            "The contents beside the documentation of the API",
            HandbookContents.ofDocs(RESOURCES, PROBLEMS)));
  }

  private static Fixture contents(String name, HandbookContents contents) {
    return new Fixture(
        "catalogue",
        "handbookContents",
        name,
        Map.of("contents", contents),
        words -> HandbookComponents.handbookContents(words, contents));
  }
}
