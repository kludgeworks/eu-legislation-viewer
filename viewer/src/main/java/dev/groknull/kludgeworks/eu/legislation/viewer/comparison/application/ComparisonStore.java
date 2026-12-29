// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonKept;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import java.util.List;
import java.util.Optional;

/**
 * The comparisons that were worked out, by the compared texts, each with its version. The version
 * names the rules that worked it out and the replacements in Cellar that it read.
 */
public interface ComparisonStore {

  /**
   * Returns how the text {@code from} became the text {@code to}, if it is kept with {@code
   * version}. Each difference is as the store keeps it ({@link Difference#kept}).
   */
  Optional<Comparison> find(TextId from, TextId to, String version);

  /**
   * Returns the compact differing-table summaries of {@code from} to {@code to}, if kept and worked
   * out under {@code version}.
   */
  default Optional<List<Difference.OccurrenceTables>> findTables(
      TextId from, TextId to, String version) {
    return find(from, to, version).map(Comparison::tables);
  }

  /**
   * Returns the occurrence of the difference {@code id} in the comparison of {@code from} with
   * {@code to} whole, as the view shows it, if the store keeps it apart. It keeps it apart if the
   * comparison has it cut down ({@link Difference#kept}).
   */
  Optional<Element> whole(TextId from, TextId to, DifferenceId id);

  /**
   * Keeps the comparison with {@code version}, in place of one of another version. It keeps each
   * difference as {@link Difference#kept} gives it, and the whole occurrence of each that this cuts
   * down apart. The comparison can be kept already if another caller also worked it out. If it was
   * not, it publishes {@link ComparisonKept} in the same transaction.
   *
   * @return the comparison as the store keeps it, as {@link #find} gives it
   */
  Comparison add(Comparison comparison, String version);

  /**
   * Removes every comparison of {@code text}, from it or to it.
   *
   * @return how many were removed
   */
  int remove(TextId text);

  /**
   * Removes the comparison of {@code from} with {@code to}.
   *
   * @return whether it was kept
   */
  boolean remove(TextId from, TextId to);
}
