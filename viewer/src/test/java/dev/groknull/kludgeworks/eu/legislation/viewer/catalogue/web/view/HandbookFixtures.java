// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import java.util.List;
import java.util.Map;

/**
 * The fixtures of the contents beside a page of reference, with two resources of the API. The title
 * of a resource is data: the documentation of the API gives it, in English.
 */
final class HandbookFixtures {
  private static final List<ApiResourceView> RESOURCES =
      List.of(
          new ApiResourceView("search", "Search", output -> {}),
          new ApiResourceView("history", "History", output -> {}));
  private static final List<ApiTermView> PROBLEMS =
      List.of(new ApiTermView("text-failed", output -> {}));

  private HandbookFixtures() {}

  /** Returns the fixtures, in the order of the gallery. */
  static List<Fixture> all() {
    return List.of(
        new Fixture(
            "handbookContents",
            "The contents beside the About page",
            Map.of("contents", HandbookContents.ofAbout(RESOURCES, PROBLEMS))),
        new Fixture(
            "handbookContents",
            "The contents beside the documentation of the API",
            Map.of("contents", HandbookContents.ofDocs(RESOURCES, PROBLEMS))));
  }
}
