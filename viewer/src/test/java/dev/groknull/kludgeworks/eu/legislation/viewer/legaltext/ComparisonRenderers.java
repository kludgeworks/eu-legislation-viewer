// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import java.util.Set;

/**
 * The two renderers of the legal text, bound to the image files of two texts of a comparison, for
 * the tests of the comparison's pages: {@link LegalHtml}, and {@link LegalRenderer}, the reference.
 */
public final class ComparisonRenderers {
  private static final LegalRenderer JTE =
      new LegalRenderer(TemplateEngine.createPrecompiled(ContentType.Html));

  private ComparisonRenderers() {}

  /** Returns {@link LegalHtml} bound to the image files of {@code before} and {@code after}. */
  public static LegalHtml compose(
      TextId before, Set<String> beforeFiles, TextId after, Set<String> afterFiles) {
    return new LegalHtml().forComparison(before, beforeFiles, after, afterFiles, "v1");
  }

  /** Returns {@link LegalRenderer} bound to the image files of {@code before} and {@code after}. */
  public static LegalRenderer jte(
      TextId before, Set<String> beforeFiles, TextId after, Set<String> afterFiles) {
    return JTE.forComparison(before, beforeFiles, after, afterFiles, "v1");
  }
}
