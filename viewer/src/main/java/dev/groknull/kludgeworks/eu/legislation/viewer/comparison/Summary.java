// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * What the differences that a page shows have in them, for its summary and its legend ({@link
 * TheChangesOfAnAct#summary}).
 *
 * <ul>
 *   <li>The legend names only the edits that the page shows: inserted words, deleted words, and the
 *       words of a correction.
 *   <li>The words of a correction count only as a correction, not as inserted or deleted words.
 *   <li>If one known act made every difference, the summary names it. If a difference has no known
 *       act, or two acts made the differences, it names none.
 * </ul>
 *
 * @param inserted whether the page shows inserted words
 * @param deleted whether the page shows deleted words
 * @param corrected whether the page shows the words of a correction
 * @param by the one act that made every difference. Null if there is none.
 */
@ValueObject
public record Summary(
    boolean inserted, boolean deleted, boolean corrected, @Nullable ActIdentifier by) {}
