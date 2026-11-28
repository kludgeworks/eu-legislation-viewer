// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.util.Arrays;

/**
 * The kinds of provision that the words of the viewer name, where the num of a provision does not
 * say its kind. For example, the num "(a)" is of a point. The bundle has the noun of each kind
 * ({@code provision.kind}).
 */
enum ProvisionKind {
  PARAGRAPH,
  SUBPARAGRAPH,
  RECITAL,
  CITATION,
  INDENT,
  DEFINITION,
  ARTICLE,
  ANNEX,
  POINT;

  /**
   * Returns the kind that the text calls {@code kind}. A kind with no noun of its own is a point.
   */
  static ProvisionKind of(String kind) {
    return Arrays.stream(values())
        .filter(each -> each.name().equalsIgnoreCase(kind))
        .findFirst()
        .orElse(POINT);
  }

  /** Returns the noun of {@code count} provisions of this kind. For example, "indents". */
  Message noun(int count) {
    return Message.of("provision.kind").with("kind", this).with("count", count);
  }

  /**
   * Returns the noun of {@code count} provisions of this kind, as the first word of a name. For
   * example, "Points".
   */
  Message first(int count) {
    return Message.of("provision.kind.first").with("kind", this).with("count", count);
  }
}
