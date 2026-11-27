// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import org.jspecify.annotations.Nullable;

/**
 * A link as an argument of a {@link Message}: where it goes and what it says. It says a message, or
 * a string of data such as the number of an act.
 *
 * @param href the address
 * @param says what the link says, as a message. Null if it says {@code data}.
 * @param data what the link says, as data. Null if it says {@code says}.
 */
public record Link(String href, @Nullable Message says, @Nullable String data) {

  public Link {
    if ((says == null) == (data == null)) {
      throw new IllegalArgumentException("A link says a message or data, and not the two");
    }
  }

  /** Returns a link to {@code href} that says {@code message}. */
  public static Link saying(String href, Message message) {
    return new Link(href, message, null);
  }

  /** Returns a link to {@code href} that shows {@code data} as it is. */
  public static Link naming(String href, String data) {
    return new Link(href, null, data);
  }
}
