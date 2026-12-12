// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import java.net.URI;
import org.jspecify.annotations.Nullable;

/**
 * A link as an argument of a {@link Message}: where it goes and what it says. It says a message, or
 * a string of data such as the number of an act.
 *
 * <p>A link that leaves the viewer says where it opens ({@link #opening}). The page shows an arrow
 * after it, and the words for a reader who does not see the arrow.
 *
 * @param href the address
 * @param says what the link says, as a message. Null if it says {@code data}.
 * @param data what the link says, as data. Null if it says {@code says}.
 * @param opens where the link opens, for a link that leaves the viewer. For example, "(opens
 *     EUR-Lex)". Null for a link to a page of the viewer.
 * @param title the words of the hover, as data. For example, how an act was published. Null for
 *     none.
 */
public record Link(
    String href,
    @Nullable Message says,
    @Nullable String data,
    @Nullable Message opens,
    @Nullable String title) {
  public Link {
    if ((says == null) == (data == null)) {
      throw new IllegalArgumentException("A link says a message or data, and not the two");
    }
    if (!withinTheViewerOrOnTheWeb(href)) {
      throw new IllegalArgumentException(
          "A link goes to an address of the viewer or to an http address: " + href);
    }
  }

  /**
   * Returns whether {@code href} has no scheme, or the scheme http or https. A renderer writes the
   * address as it is, so an address with a different scheme, such as a script, is not a link. An
   * address that is not a URI is not a link either.
   */
  private static boolean withinTheViewerOrOnTheWeb(String href) {
    URI address;
    try {
      address = URI.create(href);
    } catch (IllegalArgumentException e) {
      return false;
    }
    var scheme = address.getScheme();
    return scheme == null || "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
  }

  /** Returns a link to {@code href} that says {@code message}. */
  public static Link saying(String href, Message message) {
    return new Link(href, message, null, null, null);
  }

  /** Returns a link to {@code href} that shows {@code data} as it is. */
  public static Link naming(String href, String data) {
    return new Link(href, null, data, null, null);
  }

  /** What a link that opens EUR-Lex says, as data: its name. */
  private static final String EUR_LEX = "EUR-Lex";

  /** Returns this link as a link that leaves the viewer and opens EUR-Lex. */
  public Link toEurLex() {
    return opening(Message.of("journal.opens"));
  }

  /**
   * Returns whether the link says where it opens: a link that says "EUR-Lex" and opens EUR-Lex. A
   * reader who does not see the arrow then does not hear "EUR-Lex" two times.
   */
  public boolean saysWhereItOpens() {
    return EUR_LEX.equals(data) && Message.of("journal.opens").equals(opens);
  }

  /** Returns this link as a link that leaves the viewer, with {@code where} it opens. */
  public Link opening(Message where) {
    return new Link(href, says, data, where, title);
  }

  /** Returns this link with {@code hover} as the words of its hover, or with none for null. */
  public Link titled(@Nullable String hover) {
    return new Link(href, says, data, opens, hover);
  }
}
