// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.Link;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.util.List;

/**
 * The About page: what the viewer is, what it keeps about a reader, and the build. The words are in
 * the bundle. The page gives the links that two of its sentences have.
 *
 * @param authentic the sentences that say that only the Official Journal is authentic, with the
 *     link to EUR-Lex
 * @param source the sentences that say where the texts come from, with the link to the
 *     documentation of the API
 * @param release the release of the build, for example {@code 2026.11.7}
 * @param contents the contents beside the page
 */
public record AboutPage(
    Message authentic, Message source, String release, HandbookContents contents) {
  private static final String EUR_LEX = "https://eur-lex.europa.eu/";

  /** Returns the About page of the build {@code release}, with the sections of the API. */
  public static AboutPage of(
      String release, List<ApiResourceView> resources, List<ApiTermView> problems) {
    var contents = HandbookContents.ofAbout(resources, problems);
    return new AboutPage(
        Message.of("about.what.authentic")
            .with("eurlex", Link.naming(EUR_LEX, "EUR-Lex").toEurLex()),
        Message.of("about.what.source")
            .with("api", Link.saying(contents.docs(), Message.of("api.heading"))),
        release,
        contents);
  }
}
