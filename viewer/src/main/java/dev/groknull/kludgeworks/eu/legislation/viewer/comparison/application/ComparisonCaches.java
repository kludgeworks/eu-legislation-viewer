// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

/** The caches that the services of the module use, by name. The infrastructure configures them. */
public final class ComparisonCaches {
  /**
   * The replacements that pair two occurrences of two texts ({@link ReplacedOccurrences}), by the
   * identities of the texts. A change to the amendments of an act in Cellar empties it.
   */
  public static final String REPLACED = "replaced-occurrences";

  private ComparisonCaches() {}
}
