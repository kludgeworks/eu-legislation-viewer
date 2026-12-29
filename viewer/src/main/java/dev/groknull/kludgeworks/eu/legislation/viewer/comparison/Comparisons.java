// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Comparisons of stored texts. Each comparison is worked out once, the first time that it is asked
 * for, and then kept. A kept comparison that an earlier version of the rules worked out is worked
 * out again.
 */
public interface Comparisons {

  /**
   * Returns how the text {@code from} became the text {@code to}. The comparison is the kept one,
   * or it is worked out now. Returns none if one of the texts is not stored.
   */
  Optional<Comparison> between(TextId from, TextId to);

  /**
   * Returns the difference {@code id} in the comparison of {@code from} with {@code to}, with its
   * occurrence whole. An annex inserted whole is in {@link #between} with only its opening, because
   * the store does not keep the whole annex. Then the two texts are compared again for it. Returns
   * none if there is no such difference.
   */
  Optional<Difference> difference(TextId from, TextId to, DifferenceId id);

  /**
   * Returns the version whose text first has each change of {@code changes}, by the identity of its
   * difference, from the kept comparisons of the neighbouring versions ({@code
   * WhoMadeAChange.FirstTextWithTheChange}). The comparison of {@code from} with {@code to} has
   * these changes. {@code texts} are the texts of the versions, as their preparation has them: a
   * pair whose texts are not both ready is passed over.
   */
  Map<DifferenceId, Version> appeared(
      Timeline timeline,
      Map<Version, Text> texts,
      Version from,
      Version to,
      Set<DifferenceId> changes);

  /**
   * Returns the compact table-diff summaries of each consecutive pair of built texts between {@code
   * from} and {@code to}, in chronological order. Pairs whose stored comparison has not been worked
   * out yet are worked out and kept. Pairs where either text is missing are omitted.
   */
  default List<StepTables> tableSteps(
      Timeline timeline, Map<Version, Text> texts, Version from, Version to) {
    return List.of();
  }
}
