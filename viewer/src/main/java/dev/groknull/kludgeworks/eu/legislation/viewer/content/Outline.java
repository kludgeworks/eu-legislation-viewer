// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import java.util.List;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The outline of a text.
 *
 * <p>It holds the occurrences of the text that have a title, in order. These are the occurrences
 * with a rank in legal-text: articles, annexes, divisions and the headed levels of an annex. Each
 * occurrence holds the occurrences ranked below it, until the next occurrence of its rank or
 * higher. The levels of an annex, which legal-text keeps flat, also nest by their rank. It does not
 * hold an occurrence in a kept deletion. For example, the version of 2018/2019 of 23 June 2025
 * keeps Article 2 and Annex II, deleted by 2019/2072, and its outline does not list them.
 *
 * <p>It does not hold an occurrence in a row of a table. A table is one block of the occurrence
 * that holds it, and the comparison compares it as one block. For example, Annex II of 1221/2009
 * has the headed levels A.4 and A.5 in the cells of a table, and the outline of the version of 18
 * September 2017 does not list them. The table of contents of EUR-Lex does not list them either.
 *
 * <p>It also holds the eIds of all its occurrences, with a title or not, and also those in a kept
 * deletion. These find an occurrence for a {@code Location}, so that a place that Cellar names at a
 * deleted provision finds it. It does not hold the eIds of the occurrences in a row of a table.
 *
 * <p>It also holds the tags of the text ({@link Tagging}). A consolidated text tags the wording
 * that an act gave, with the act. For example, the version of 2015/1998 of 7 June 2017 tags point
 * 4.1.3.3 of its annex with 2017/815.
 *
 * @param entries the outermost occurrences, without those in a kept deletion or in a row of a table
 * @param eIds the eIds of all its occurrences and other containers that have one, in document
 *     order, with those in a kept deletion and without those in a row of a table
 * @param tags the tags of the text, by the part of the text that each tag is on
 */
@ValueObject
public record Outline(List<Entry> entries, List<String> eIds, Tagging tags) {

  public Outline {
    entries = List.copyOf(entries);
    eIds = List.copyOf(eIds);
  }

  /** Returns the outline of a text that has no occurrences. */
  public static Outline empty() {
    return new Outline(List.of(), List.of(), Tagging.none());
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
  public record Entry(String eId, String kind, String num, String heading, List<Entry> entries) {

    public Entry {
      entries = List.copyOf(entries);
    }
  }
}
