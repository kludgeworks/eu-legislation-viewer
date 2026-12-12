// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.InPosition;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.List;
import org.jspecify.annotations.NullMarked;

/**
 * The later legal text of a comparison with its differences placed where they stand.
 *
 * <ul>
 *   <li>An inserted or changed occurrence takes its difference's shown occurrence, with its {@code
 *       diff:ins} and {@code diff:del} edit marks, while keeping any kept deletions ({@code
 *       deleted}) and live child occurrences of the later text.
 *   <li>A deleted occurrence stands beside the live occurrence that {@link Difference.Where#stands}
 *       cites (before it, after it and what is in it, or inside an occurrence whose child
 *       occurrences were all deleted), or at the end of the text when {@code stands} is null.
 *   <li>Each difference appears one time, marked on its {@code occurrence} with its 1-based {@code
 *       change} number in text order and its lowercase {@code changeKind} ({@code inserted}, {@code
 *       deleted} or {@code changed}). Occurrences inside kept deletions are never matched.
 *   <li>A footnote that the later text has shows one time, where the later text has it, with the
 *       edits of the difference that refers to it (for example {@code diff="ins"} on an inserted
 *       footnote). The references in the difference go to it. A footnote that only the earlier text
 *       has (of removed words or of a deleted occurrence) shows with its difference, with a local
 *       id {@code note-change-N-k}.
 * </ul>
 *
 * <p>Null-marked here: it is built apart from the module's base types so it can call {@code model}
 * without a target cycle, while exporting the rest of the package.
 */
@NullMarked
public final class ChangesInPosition {
  private ChangesInPosition() {}

  /**
   * Returns {@code later} with {@code differences}, in comparison order, placed at their positions.
   * Accepts both full differences and differences cut down by {@link Difference#kept}. The input
   * trees are immutable and can be reused.
   */
  public static Element of(Element later, List<Difference> differences) {
    return InPosition.of(later, differences);
  }
}
