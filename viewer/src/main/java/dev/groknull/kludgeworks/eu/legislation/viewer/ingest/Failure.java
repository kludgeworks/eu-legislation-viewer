// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest;

import dev.groknull.kludgeworks.eu.legislation.rules.BusinessRule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;

/** The reason why a text could not be built. */
public enum Failure {
  /** Cellar has no Formex of it in the language. */
  NO_FORMEX,
  /**
   * It is not a legal act that the viewer shows. For example, it is a notice, case law or the table
   * of contents of the OJ. Or its package holds more than one document and does not say which
   * document is the text, as for the treaties in OJ C 326/2012.
   */
  OUT_OF_SCOPE,
  /**
   * The Formex that Cellar has under its CELEX number belongs to another document. It is another
   * version of the consolidation, or the Formex of an OJ act. For example, in English and in
   * Italian, 02013D0255-20160529 holds the version of 2016-10-01.
   *
   * <p>The stylesheet of the converter decides the rule, so the mark is on this constant.
   */
  @BusinessRule(
      group = RuleGroup.THE_TEXT_OF_A_VERSION,
      name = "the-formex-of-a-different-document")
  MISFILED,
  /** Its Formex uses something that the converter does not handle yet. */
  UNSUPPORTED,
  /**
   * The Publications Office did not answer on any attempt. It was not reached, too slow, or busy.
   */
  UNAVAILABLE,
  /** Anything else, on every attempt. */
  ERROR;

  /**
   * Returns whether another attempt may help. The Publications Office may answer, or a fault may be
   * fixed.
   */
  public boolean retryable() {
    return switch (this) {
      case UNAVAILABLE, ERROR -> true;
      case NO_FORMEX, OUT_OF_SCOPE, MISFILED, UNSUPPORTED -> false;
    };
  }
}
