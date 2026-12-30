// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The comparisons that were worked out, by the compared texts and their version. The version names
 * the rules that worked a comparison out and the replacements in Cellar that it read. It is a
 * cache: it can lose a comparison at any time, and it never fails.
 */
public interface ComparisonStore {

  /**
   * Returns how the text {@code from} became the text {@code to}, if it is kept with {@code
   * version}. Each difference is as the store keeps it ({@link Difference#kept}).
   */
  Optional<Comparison> find(TextId from, TextId to, String version);

  /**
   * Returns the index of the comparison of {@code from} with {@code to}, if it is kept with {@code
   * version}. It is read without the comparison.
   */
  Optional<Index> findIndex(TextId from, TextId to, String version);

  /**
   * Keeps the comparison with {@code version}, and its index. It keeps each difference as {@link
   * Difference#kept} gives it, so it does not keep the whole of an inserted annex.
   *
   * @return the comparison as the store keeps it, as {@link #find} gives it, even if it could not
   *     be kept
   */
  Comparison add(Comparison comparison, String version);

  /**
   * What a page over many steps needs of a comparison.
   *
   * @param differences the identities of its differences
   * @param tables its differing tables ({@link Comparison#tables})
   */
  record Index(Set<DifferenceId> differences, List<Difference.OccurrenceTables> tables) {
    public Index {
      differences = Set.copyOf(differences);
      tables = List.copyOf(tables);
    }

    /** Returns the index of {@code comparison}. */
    public static Index of(Comparison comparison) {
      return new Index(
          comparison.differences().stream().map(DifferenceId::of).collect(Collectors.toSet()),
          comparison.tables());
    }
  }
}
