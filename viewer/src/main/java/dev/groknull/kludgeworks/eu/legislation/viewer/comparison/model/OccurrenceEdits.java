// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonRuleBook;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Table;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Occurrences.Occurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.FigureComparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * How the own blocks and footnotes of an occurrence differ from those of the occurrence that it
 * was.
 *
 * @param blocks its own blocks as they show: a changed block with its edits word by word, an
 *     inserted block whole as an insertion, and each deleted block whole as a deletion, where it
 *     stood. It counts the edited words of the blocks and of the footnotes.
 * @param footnotes its footnotes, with their edits against the footnotes that it had, with the
 *     deleted footnotes where they stood. Null if the footnotes say the same.
 * @param tables differing tables of the occurrence's own blocks, in order
 */
record OccurrenceEdits(Pieces.Shown blocks, @Nullable Element footnotes, List<Table> tables) {

  /**
   * Returns how {@code to} differs from {@code from}. Returns null if the two occurrences say the
   * same.
   */
  static @Nullable OccurrenceEdits of(Occurrence from, Occurrence to) {
    var edits = Seam.EDITS;
    // What the two occurrences say is worked out from their own blocks and footnotes alone. Most
    // occurrences of
    // two versions have the same ones, which say the same without working it out.
    if ((from.blocks().equals(to.blocks()) && from.footnotes().equals(to.footnotes()))
        || numbered(from).equals(numbered(to))) {
      return null;
    }
    var blocks = new Pieces.Shown();
    var tables = new ArrayList<Table>();
    var before = from.blocks();
    var after = to.blocks();
    var differing = Seam.PIECES.differing(before, after, from.keys(), to.keys());
    var grouped = Tables.groupByAt(differing);
    var changes = grouped.changes();
    var inserts = grouped.inserts();
    var deletes = grouped.deletes();
    int earlierTable = 0;
    int laterTable = 0;
    int b = 0;
    for (int a = 0; a <= after.size(); a++) {
      for (var _ : deletes.getOrDefault(a, List.of())) {
        var was = before.get(b++);
        if ("table".equals(was.name())) {
          var diffed = Seam.TABLES.deleted(earlierTable++, laterTable, was);
          blocks.delete(a, diffed.edited());
          tables.add(diffed.table());
        } else {
          blocks.delete(a, edits.shown(was, null));
        }
      }
      if (a == after.size()) {
        break;
      }
      var is = after.get(a);
      var ch = changes.get(a);
      var ins = inserts.get(a);
      if (ins != null) {
        if ("table".equals(is.name())) {
          var diffed = Seam.TABLES.inserted(laterTable++, is);
          blocks.replace(a, diffed.edited());
          tables.add(diffed.table());
        } else {
          blocks.replace(a, edits.shown(null, is));
        }
      } else if (ch != null) {
        var was = before.get(b++);
        if ("table".equals(was.name()) && "table".equals(is.name())) {
          var diffed = Seam.TABLES.diff(laterTable++, earlierTable++, was, is);
          blocks.replace(a, diffed.edited());
          tables.add(diffed.table());
        } else if ("table".equals(was.name()) || "table".equals(is.name())) {
          if ("table".equals(was.name())) {
            var d = Seam.TABLES.deleted(earlierTable++, laterTable, was);
            blocks.delete(a, d.edited());
          } else {
            blocks.delete(a, edits.shown(was, null));
          }
          if ("table".equals(is.name())) {
            var d = Seam.TABLES.inserted(laterTable++, is);
            blocks.replace(a, d.edited());
            tables.add(d.table());
          } else {
            blocks.replace(a, edits.shown(null, is));
          }
        } else if (Seam.RULES.figure(was, is) == FigureComparison.BEFORE_AND_AFTER) {
          blocks.delete(a, edits.shown(was, null));
          blocks.replace(a, edits.shown(null, is));
        } else {
          blocks.replace(a, edits.shown(was, is));
        }
      } else {
        var was = before.get(b++);
        if ("table".equals(was.name())) {
          earlierTable++;
        }
        if ("table".equals(is.name())) {
          laterTable++;
        }
      }
    }
    @Nullable Element footnotes = null;
    if (Seam.RULES.footnotesDiffer(keys(from.footnotes()), keys(to.footnotes()))) {
      var edited =
          edits.shown(Differ.footnotes(from.footnotes()), Differ.footnotes(to.footnotes()));
      footnotes = edited.element();
      blocks.count(edited);
    }
    return new OccurrenceEdits(blocks, footnotes, tables);
  }

  /**
   * Returns what the own blocks of {@code occurrence} say, and what the footnotes that they refer
   * to say, as the comparison matches them. Its num is as the rule
   * full-stop-after-a-number-is-no-change reads it. An occurrence whose footnote an act changed
   * differs.
   */
  private static List<String> numbered(Occurrence occurrence) {
    var wording = new ArrayList<String>();
    for (var block : occurrence.blocks()) {
      var said = Seam.WORDING.matched(block);
      wording.add(block.name().equals("num") ? Seam.WORDS.num(said) : said);
    }
    occurrence
        .footnotes()
        .forEach(footnote -> wording.add("footnote:" + Seam.WORDING.matched(footnote)));
    return wording;
  }

  /** Returns what each of {@code footnotes} says, as a comparison matches it. */
  private static List<String> keys(List<Element> footnotes) {
    return footnotes.stream().map(Seam.WORDING::matched).toList();
  }

  private static final class Seam {
    static final Edits EDITS = ComparisonRuleBook.seam(Edits.class);
    static final Tables TABLES = ComparisonRuleBook.seam(Tables.class);
    static final Wording WORDING = ComparisonRuleBook.seam(Wording.class);
    static final WordsOfAText WORDS = ComparisonRuleBook.seam(WordsOfAText.class);
    static final Pieces PIECES = ComparisonRuleBook.seam(Pieces.class);
    static final EditsOfAnOccurrence RULES = ComparisonRuleBook.seam(EditsOfAnOccurrence.class);
  }
}
