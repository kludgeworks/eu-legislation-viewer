// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * An act's page while the viewer looks the act up at the Publications Office, because the catalogue
 * does not have it yet. The page keeps the address that the reader asked for. When the lookup ends,
 * the page becomes the page of that address, or says that no act has it, or that the Publications
 * Office did not answer. It has no words: the template says each message in the language of the
 * reader.
 *
 * @param title the title of the page
 * @param line what the page says while it waits. For example, "The viewer gets reg/2005/396 from
 *     the Publications Office…".
 * @param eli the ELI of the act, as the page names it. For example, reg/2005/396.
 * @param self the address of the page, which it asks for again when the act is found
 * @param events the stream that says when the lookup ends
 * @param unanswered what can help if the Publications Office does not answer
 */
public record ActLookupPage(
    Message title, Message line, String eli, String self, String events, Unanswered unanswered) {

  /** Returns the page of {@code self}, an address of the act that {@code eli} names. */
  public static ActLookupPage of(Eli eli, String self) {
    return new ActLookupPage(
        Message.of("lookup.title").with("number", eli.path()),
        looking(eli.path()),
        eli.path(),
        self,
        Links.actLookup(eli) + "?page=" + URLEncoder.encode(self, StandardCharsets.UTF_8),
        new Unanswered(self, eli.eurLex().toString()));
  }

  /** Returns the line that says that the viewer looks up the act that {@code number} names. */
  static Message looking(String number) {
    return Message.of("lookup.looking").with("number", number);
  }

  /** Returns the title of the page that says that no act has the ELI {@code eli}. */
  public static Message missing(String eli) {
    return Message.of("lookup.missing.title").with("eli", eli);
  }
}
