// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

import dev.kludgeworks.eulaw.content.AttributeValues.OccurrenceKind;
import java.util.List;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The outline of a text.
 *
 * <p>It holds the occurrences of the text that have a title, in order. These are the occurrences
 * with a rank in legal-text: articles, annexes, divisions and the headed levels of an annex. Each
 * occurrence holds the occurrences ranked below it, until the next occurrence of its rank or
 * higher. The levels of an annex, which legal-text keeps flat, also nest by their rank.
 *
 * <p>The entries exclude kept deletions and occurrences in them. They also exclude occurrences in
 * table rows. For example, Annex II of 1221/2009 has the headed levels A.4 and A.5 in table cells.
 *
 * <p>The list of eIds includes kept deletions and occurrences in them. A place that Cellar names
 * can refer to these eIds.
 *
 * <p>The live set holds the eIds of occurrences that are not a kept deletion and are not in one.
 * The text of 752/1993 of 1 July 2004 keeps the deleted Article 10 and has a live Article 10. Both
 * have the eId {@code art_10}, which is in the live set. The text of 2018/2019 of 23 June 2025 has
 * only a kept Article 2. Its live set does not include {@code art_2}.
 *
 * <p>{@link Content#tags} gives the tags of the text.
 *
 * @param entries the outermost live occurrences outside the rows of tables
 * @param eIds the eIds of all its occurrences and other containers that have one, in document
 *     order, with those in a kept deletion and without those in a row of a table
 * @param live the eIds in that list of the occurrences and other containers that are not a kept
 *     deletion and are not in one
 */
@ValueObject
public record Outline(List<Entry> entries, List<String> eIds, Set<String> live) {

  public Outline {
    entries = List.copyOf(entries);
    eIds = List.copyOf(eIds);
    live = Set.copyOf(live);
  }

  /** Returns the outline of a text that has no occurrences. */
  public static Outline empty() {
    return new Outline(List.of(), List.of(), Set.of());
  }

  /**
   * An occurrence in the outline.
   *
   * @param eId its eId, where the text has it. For example, {@code art_3} or {@code anx/pnt_1.2}.
   * @param kind its kind in legal-text. For example, article, annex, division or level.
   * @param num its label as the page prints it. For example, "Article 3", "ANNEX" or "1.2". Empty
   *     if it has none.
   * @param heading its heading as the page prints it, with its lines joined by spaces. Empty if it
   *     has none.
   * @param entries the occurrences ranked below it, in order
   */
  @ValueObject
  public record Entry(
      String eId, @Nullable OccurrenceKind kind, String num, String heading, List<Entry> entries) {

    public Entry {
      entries = List.copyOf(entries);
    }
  }
}
