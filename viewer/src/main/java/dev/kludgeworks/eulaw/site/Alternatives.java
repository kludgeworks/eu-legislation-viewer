// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.site;

import java.util.List;

/**
 * A list as an argument of a {@link Message}, of which one item is true. It shows as a list in
 * words with "or": "a, b or c". A plain list shows with "and".
 *
 * @param items the items. Each is an argument that a message can show.
 */
public record Alternatives(List<?> items) {
  public Alternatives {
    items = List.copyOf(items);
  }
}
