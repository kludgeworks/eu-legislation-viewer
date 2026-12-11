// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Link;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.util.List;

/**
 * What the About page shows: what the viewer is, what it keeps about a reader, and the build. The
 * words are in the bundle. The view gives the links that two of its sentences have.
 *
 * @param authentic the sentences that say that only the Official Journal is authentic, with the
 *     link to EUR-Lex
 * @param source the sentences that say where the texts come from, with the link to the
 *     documentation of the API
 * @param cookies the cookies in which the viewer keeps something about a reader
 * @param release the release of the build, for example {@code 2026.11.7}
 * @param contents the contents beside the page
 */
public record AboutView(
    Message authentic,
    Message source,
    List<Cookie> cookies,
    String release,
    HandbookContents contents) {
  /**
   * A cookie of the viewer, as the page names it.
   *
   * @param name its name, as the browser shows it
   * @param meaning what the viewer keeps in it
   */
  public record Cookie(String name, Message meaning) {}

  public AboutView {
    cookies = List.copyOf(cookies);
  }

  private static final String EUR_LEX = "https://eur-lex.europa.eu/";

  /**
   * Returns the About page of the build {@code release}, with the resources and the problem types
   * of the API in its contents.
   */
  public static AboutView of(
      String release, List<HandbookContents.Resource> resources, List<String> problems) {
    var contents = HandbookContents.ofAbout(resources, problems);
    return new AboutView(
        Message.of("about.what.authentic")
            .with("eurlex", Link.naming(EUR_LEX, "EUR-Lex").toEurLex()),
        Message.of("about.what.source")
            .with("api", Link.saying(contents.docs(), Message.of("api.heading"))),
        List.of(
            new Cookie(Frame.THEME, Message.of("about.privacy.theme")),
            new Cookie(Frame.SEARCH, Message.of("about.privacy.search"))),
        release,
        contents);
  }
}
