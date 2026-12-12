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
 *   <li>A footnote of the later text shows one time, where the later text has it, with the mark of
 *       the footnote: inserted only if the earlier text has no footnote with the same words.
 *   <li>A reference is inserted in inserted words, or if its provision did not refer to that
 *       footnote before. It is removed in removed words.
 *   <li>A removed footnote with the words of a footnote of the later text does not show: the
 *       removed reference goes to that footnote. Another removed footnote that a reference goes to
 *       shows with its difference ({@code note-change-N-k}).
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
   *
   * @param earlier the text that the differences compare {@code later} with. Its footnotes tell
   *     which footnotes of {@code later} are new.
   * @param later the text that the differences compare with {@code earlier}
   * @param differences the differences of {@code later} from {@code earlier}
   */
  public static Element of(Element earlier, Element later, List<Difference> differences) {
    return InPosition.of(earlier, later, differences);
  }
}
