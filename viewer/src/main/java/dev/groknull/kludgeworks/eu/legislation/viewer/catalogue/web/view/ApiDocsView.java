// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame;
import java.util.List;

/**
 * What the documentation of the API shows around the sections of the modules: the contents beside
 * it, the examples that the sections show, and the scripts of the examples.
 *
 * @param contents the contents beside the page
 * @param examples the recorded examples of the API, by their names
 * @param scripts the scripts that colour the examples and make tabs of them
 */
public record ApiDocsView(HandbookContents contents, ApiExamples examples, Scripts scripts) {
  /**
   * The addresses of the scripts of the examples. The page writes them in its content, so a boosted
   * swap of the content keeps them.
   *
   * @param highlight highlight.js
   * @param highlightHttp the language HTTP of highlight.js
   * @param examples {@code js/examples.js}
   */
  public record Scripts(String highlight, String highlightHttp, String examples) {}

  /**
   * Returns the documentation of the API with the {@code resources} and the {@code problems} in its
   * contents, and the scripts of {@code assets}.
   */
  public static ApiDocsView of(
      Frame.Assets assets,
      List<HandbookContents.Resource> resources,
      List<String> problems,
      ApiExamples examples) {
    return new ApiDocsView(
        HandbookContents.ofDocs(resources, problems),
        examples,
        new Scripts(assets.highlight(), assets.highlightHttp(), assets.examples()));
  }
}
