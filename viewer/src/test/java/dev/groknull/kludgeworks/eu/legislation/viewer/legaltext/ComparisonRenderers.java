// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import java.util.Set;

/**
 * The renderer of the legal text ({@link LegalHtml}) bound to the image files of two texts of a
 * comparison, for the tests of the comparison's pages.
 */
public final class ComparisonRenderers {

  private ComparisonRenderers() {}

  /** Returns {@link LegalHtml} bound to the image files of {@code before} and {@code after}. */
  public static LegalHtml compose(
      TextId before, Set<String> beforeFiles, TextId after, Set<String> afterFiles) {
    return new LegalHtml().forComparison(before, beforeFiles, after, afterFiles, "v1");
  }
}
