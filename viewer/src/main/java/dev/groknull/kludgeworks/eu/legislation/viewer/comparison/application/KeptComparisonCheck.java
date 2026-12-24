// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonKept;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Deletes a kept comparison whose text the content module no longer has.
 *
 * <p>A comparison can be kept after its text was replaced, if it was worked out while the text was
 * replaced. So when a comparison is kept, its texts are checked, and it is deleted if one is gone.
 * Whichever comes last, the deletion or the check, deletes it.
 */
@Component
class KeptComparisonCheck {
  private static final Logger LOG = LoggerFactory.getLogger(KeptComparisonCheck.class);

  private final ComparisonStore comparisons;
  private final Content content;

  KeptComparisonCheck(ComparisonStore comparisons, Content content) {
    this.comparisons = comparisons;
    this.content = content;
  }

  @ApplicationModuleListener
  void on(ComparisonKept kept) {
    if (content.contains(kept.from()) && content.contains(kept.to())) {
      return;
    }
    if (comparisons.remove(kept.from(), kept.to())) {
      LOG.info(
          "Removed the comparison of text {} with {}, kept after one of them was replaced",
          kept.from(),
          kept.to());
    }
  }
}
