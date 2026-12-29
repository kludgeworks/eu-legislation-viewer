// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest;

import org.jmolecules.ddd.annotation.ValueObject;

/** Why a text is asked for. It decides what happens to a job that the text has already. */
@ValueObject
public enum Reason {
  /**
   * The text is needed. A finished conversion stays as it is. An unfinished {@link #ADDED} job
   * becomes a needed one.
   */
  NEEDED,
  /**
   * Cellar added the version or the language, and no reader asked. It queues as {@link #NEEDED}
   * does.
   */
  ADDED,
  /**
   * A reader asked to try again. A conversion that failed is run again, from its first attempt, if
   * another attempt may help ({@link Failure#retryable}).
   */
  RETRIED,
  /** Cellar republished the Formex. A finished conversion is run again, built or failed. */
  REPUBLISHED
}
