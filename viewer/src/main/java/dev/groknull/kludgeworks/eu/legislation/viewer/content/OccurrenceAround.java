// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/**
 * The occurrence around an occurrence of a legal text, as the comparison reads it: the occurrence
 * that holds it. The tags of a text ({@link Tagging}) do not use it: an occurrence takes tags only
 * from the occurrence whose element holds it.
 *
 * <p>Mostly it is the element of the occurrence that the occurrence is in. Legal-text keeps the
 * levels of an annex flat: each level is beside the levels that hold it, and only its eId tells
 * which level holds it. For a level of an annex, the occurrence around it is the nearest occurrence
 * whose eId its own eId hangs off. For example, {@code anx/level_ATTACHMENT-3-B/level_1/level_1} of
 * 2015/1998 is beside {@code anx/level_ATTACHMENT-3-B/level_1} in the annex, and that level holds
 * it. The occurrence around that level is {@code anx/level_ATTACHMENT-3-B}.
 */
public final class OccurrenceAround {

  private OccurrenceAround() {}

  /**
   * Returns the eId of the occurrence around the occurrence {@code eId}.
   *
   * @param eId the eId of the occurrence
   * @param parent the eId of the occurrence whose element holds it. Null if no occurrence does.
   * @param isAnOccurrence whether the text has an occurrence with an eId
   * @return the nearest occurrence that {@code eId} hangs off and that is in {@code parent}, else
   *     {@code parent}
   */
  public static @Nullable String of(
      String eId, @Nullable String parent, Predicate<String> isAnOccurrence) {
    for (var slash = eId.lastIndexOf('/'); slash > 0; slash = eId.lastIndexOf('/', slash - 1)) {
      var holder = eId.substring(0, slash);
      if (holder.equals(parent)) {
        return parent;
      }
      if (isAnOccurrence.test(holder) && (parent == null || holder.startsWith(parent + "/"))) {
        return holder;
      }
    }
    return parent;
  }
}
