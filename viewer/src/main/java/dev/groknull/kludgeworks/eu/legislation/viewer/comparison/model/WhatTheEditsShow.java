// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;

/**
 * What the edits of a text show. The facts say which of the two texts have the text. The answer is
 * what its edits show.
 *
 * @param inTheEarlierText whether the earlier text has the text
 * @param inTheLaterText whether the later text has the text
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
    // Text of only the later text shows all its words inserted.
    if (!inTheEarlierText) {
      return Shown.ALL_INSERTED;
    }
    // Text of only the earlier text shows all its words deleted, as the earlier text has them.
    if (!inTheLaterText) {
      return Shown.ALL_DELETED;
    }
    // Text of both texts shows the words of the later text, and the words of the earlier text
    // deleted where they stood.
    return Shown.EDITS_BETWEEN;
  }
}
