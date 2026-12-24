// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.core.annotation.Order;

/**
 * What the edits of a text show. The facts say which of the two texts have the text. The answer is
 * what its edits show.
 */
@Kludgement(group = RuleGroup.WHAT_COUNTS_AS_A_DIFFERENCE, name = "what-the-edits-show")
interface WhatTheEditsShow extends Rule<WhatTheEditsShow.Facts, WhatTheEditsShow.Shown> {

  /**
   * What the rule reads of a text.
   *
   * @param inTheEarlierText whether the earlier text has the text
   * @param inTheLaterText whether the later text has the text
   */
  @ValueObject
  record Facts(boolean inTheEarlierText, boolean inTheLaterText) {}

  /** What the edits of a text show. */
  enum Shown {
    /** All the words of the later text, inserted. */
    ALL_INSERTED,
    /** All the words of the earlier text, deleted, as the earlier text has them. */
    ALL_DELETED,
    /** The words of the later text, and the words of the earlier text deleted where they stood. */
    EDITS_BETWEEN
  }

  /** Text of only the later text shows all its words inserted. */
  @Order(10)
  final class TextOfOnlyTheLaterText implements WhatTheEditsShow {
    @Override
    public boolean supports(Facts facts) {
      return !facts.inTheEarlierText();
    }

    @Override
    public Shown answer(Facts facts) {
      return Shown.ALL_INSERTED;
    }
  }

  /** Text of only the earlier text shows all its words deleted, as the earlier text has them. */
  @Order(20)
  final class TextOfOnlyTheEarlierText implements WhatTheEditsShow {
    @Override
    public boolean supports(Facts facts) {
      return !facts.inTheLaterText();
    }

    @Override
    public Shown answer(Facts facts) {
      return Shown.ALL_DELETED;
    }
  }

  /**
   * Text of both texts shows the words of the later text, and the words of the earlier text deleted
   * where they stood.
   */
  @Order(30)
  final class TextOfBothTexts implements WhatTheEditsShow {
    @Override
    public Shown answer(Facts facts) {
      return Shown.EDITS_BETWEEN;
    }
  }
}
