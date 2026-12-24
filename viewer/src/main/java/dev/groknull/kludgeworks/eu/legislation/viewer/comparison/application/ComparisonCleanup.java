// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextRemoved;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextReplaced;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Deletes the comparisons of texts that the content module no longer has.
 *
 * <p>When a text is replaced, or removed because its version was withdrawn, the comparisons from it
 * and to it are deleted. Its identity is never used again, so they would never be read. {@link
 * KeptComparisonCheck} deletes a comparison that is kept after that.
 */
@Component
class ComparisonCleanup {
  private static final Logger LOG = LoggerFactory.getLogger(ComparisonCleanup.class);

  private final ComparisonStore comparisons;

  ComparisonCleanup(ComparisonStore comparisons) {
    this.comparisons = comparisons;
  }

  @ApplicationModuleListener
  void on(TextReplaced replaced) {
    var removed = comparisons.remove(replaced.replaced());
    LOG.info(
        "Removed {} comparisons of text {}, replaced by {}",
        removed,
        replaced.replaced(),
        replaced.text());
  }

  @ApplicationModuleListener
  void on(TextRemoved removed) {
    var count = comparisons.remove(removed.text());
    LOG.info(
        "Removed {} comparisons of text {} of {}, whose version was withdrawn",
        count,
        removed.text(),
        removed.celex());
  }
}
