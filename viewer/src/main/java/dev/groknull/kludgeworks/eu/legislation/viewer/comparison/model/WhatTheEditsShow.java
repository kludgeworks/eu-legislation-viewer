// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;

/**
 * What the edits of a text show. The facts say which of the two texts have the text. The answer is
 * what its edits show.
 *
 * {@snippet
 *  lang="properties" file="comparison/what-counts-as-a-difference.feature" region="what-the-edits-show"
 * }
 */
record WhatTheEditsShow(boolean inTheEarlierText, boolean inTheLaterText)
    implements Rule<WhatTheEditsShow.Shown> {

  /** What the edits of a text show. */
  enum Shown {
    /** All the words of the later text, inserted. */
    ALL_INSERTED,
    /** All the words of the earlier text, deleted, as the earlier text has them. */
    ALL_DELETED,
    /** The words of the later text, and the words of the earlier text deleted where they stood. */
    EDITS_BETWEEN
  }

  @Override
  public Shown answer() {
    if (!inTheEarlierText) {
      return Shown.ALL_INSERTED;
    }
    if (!inTheLaterText) {
      return Shown.ALL_DELETED;
    }
    return Shown.EDITS_BETWEEN;
  }
}
