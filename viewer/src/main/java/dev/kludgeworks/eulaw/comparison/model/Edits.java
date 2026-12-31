// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.content.AttributeNames.E_ID;
import static dev.kludgeworks.eulaw.content.AttributeNames.HREF;
import static dev.kludgeworks.eulaw.content.ElementNames.FIGURE;
import static dev.kludgeworks.eulaw.content.ElementNames.FOOTNOTE;
import static dev.kludgeworks.eulaw.content.ElementNames.FOOTNOTES;
import static dev.kludgeworks.eulaw.content.ElementNames.FOOTNOTE_REF;
import static dev.kludgeworks.eulaw.content.ElementNames.NUM;
import static dev.kludgeworks.eulaw.content.ElementNames.TABLE;

import dev.kludgeworks.eulaw.comparison.Difference.Table;
import dev.kludgeworks.eulaw.comparison.model.Occurrences.Occurrence;
import dev.kludgeworks.eulaw.comparison.model.WhatCountsAsADifference.FigureComparison;
import dev.kludgeworks.eulaw.comparison.model.WhatCountsAsADifference.Read;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.ElementNames;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * Shows the edits of a comparison in legal-text: its insertions and deletions. Inserted words go in
 * {@code diff:ins}, and deleted words go in {@code diff:del}. The edits are only around text, a
 * formula or an image, that is the words of a {@code t}, a {@code number}, a {@code math} or an
 * {@code img}. A quotation mark of a {@code quote} that is edited becomes such text. Thus an
 * element keeps the parent that it has in the text.
 *
 * <p>A block is read as tokens ({@link Wording}). The tokens of a {@code t}, a {@code number}, a
 * formula and an image are edited, and so are the quotation marks of a quote. The others are only
 * counted. A deleted run shows its tokens as they were, a formula as a formula. {@link Runs} writes
 * the edits.
 *
 * <p>A table is not one run of tokens. It is compared by its rows and cells. See {@link #pieces}.
 *
 * <p>The rule replaced-phrase aligns the tokens of two blocks.
 */
@Service
final class Edits {
  static final String INSERTED = "diff:ins";
  static final String DELETED = "diff:del";

  /**
   * The attribute of a footnote, or of a reference to a footnote, that only one of the two texts
   * has. Its value is "ins" or "del". The marker of a footnote and a reference to a footnote are
   * not words, so no edit is around them. With the attribute, a page can show them only with the
   * text that has them.
   */
  static final String ONLY = "diff";

  /** The value of {@link #ONLY} for what only the later text has. */
  static final String ONLY_INSERTED = "ins";

  private final Wording wording;
  private final WordsOfAText words;
  private final ObjectProvider<Tables> tables;
  private final EditsOfAnOccurrence rules;
  private final Pieces pieces;

  /**
   * Makes the editor of texts.
   *
   * @param wording the reader of blocks
   * @param words the rules about what the comparison reads
   * @param tables the editor of tables. A table can be in a cell of a table, so the editor of
   *     tables and this editor use each other: this one gets it when it compares a table.
   * @param rules the rules about what a difference is and how its edits show
   * @param pieces the matcher of pieces
   */
  Edits(
      Wording wording,
      WordsOfAText words,
      ObjectProvider<Tables> tables,
      EditsOfAnOccurrence rules,
      Pieces pieces) {
    this.wording = wording;
    this.words = words;
    this.tables = tables;
    this.rules = rules;
    this.pieces = pieces;
  }

  /**
   * Returns how {@code to} differs from {@code from}. Returns null if the two occurrences say the
   * same.
   */
  @Nullable OccurrenceEdits occurrence(Occurrence from, Occurrence to) {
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
    var differing = pieces.differing(before, after, wording.keys(before), wording.keys(after));
    var editor = this.tables.getObject();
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
        if (TABLE.equals(was.name())) {
          var diffed = editor.deleted(earlierTable++, laterTable, was);
          blocks.delete(a, diffed.edited(), b - 1);
          tables.add(diffed.table());
        } else {
          blocks.delete(a, shown(was, null), b - 1);
        }
      }
      if (a == after.size()) {
        break;
      }
      var is = after.get(a);
      var ch = changes.get(a);
      var ins = inserts.get(a);
      if (ins != null) {
        if (TABLE.equals(is.name())) {
          var diffed = editor.inserted(laterTable++, is);
          blocks.replace(a, diffed.edited());
          tables.add(diffed.table());
        } else {
          blocks.replace(a, shown(null, is));
        }
      } else if (ch != null) {
        var was = before.get(b++);
        if (TABLE.equals(was.name()) && TABLE.equals(is.name())) {
          var diffed = editor.diff(laterTable++, earlierTable++, was, is);
          blocks.replace(a, diffed.edited());
          tables.add(diffed.table());
        } else {
          changed(blocks, a, b - 1, was, is);
        }
      } else {
        var was = before.get(b++);
        if (TABLE.equals(was.name())) {
          earlierTable++;
        }
        if (TABLE.equals(is.name())) {
          laterTable++;
        }
      }
    }
    var footnotes = footnotes(from, to, blocks);
    return new OccurrenceEdits(blocks, footnotes, tables);
  }

  /**
   * Puts the changed block {@code is}, which was the block {@code earlier} of the earlier text, at
   * {@code a} of {@code blocks}.
   */
  private void changed(Pieces.Shown blocks, int a, int earlier, Element was, Element is) {
    if (rules.figure(was, is) == FigureComparison.BEFORE_AND_AFTER) {
      blocks.delete(a, shown(was, null), earlier);
      blocks.replace(a, shown(null, is));
    } else {
      blocks.replace(a, shown(was, is));
    }
  }

  /**
   * Returns the footnotes of the two occurrences with their edits, and counts them in {@code
   * blocks}. Returns null if the footnotes do not differ.
   */
  private @Nullable Element footnotes(Occurrence from, Occurrence to, Pieces.Shown blocks) {
    if (!rules.footnotesDiffer(wording.keys(from.footnotes()), wording.keys(to.footnotes()))) {
      return null;
    }
    var edited = shown(Differ.footnotes(from.footnotes()), Differ.footnotes(to.footnotes()));
    blocks.count(edited);
    return edited.element();
  }

  /**
   * Returns what the own blocks of {@code occurrence} say, and what the footnotes that they refer
   * to say, as the comparison matches them. Its num is as the rule
   * full-stop-after-a-number-is-no-change reads it. An occurrence whose footnote an act changed
   * differs.
   */
  private List<String> numbered(Occurrence occurrence) {
    var said = new ArrayList<String>();
    for (var block : occurrence.blocks()) {
      var matched = wording.matched(block);
      said.add(NUM.equals(block.name()) ? words.num(matched) : matched);
    }
    occurrence.footnotes().forEach(footnote -> said.add("footnote:" + wording.matched(footnote)));
    return said;
  }

  /**
   * Returns the text with its edits, as the rule what-the-edits-show decides.
   *
   * @param was the text as the earlier text has it. Null if only the later text has it.
   * @param is the text as the later text has it. Null if only the earlier text has it.
   */
  Edited shown(@Nullable Element was, @Nullable Element is) {
    return switch (rules.shown(was != null, is != null)) {
      case ALL_INSERTED -> whole(Objects.requireNonNull(is), INSERTED);
      case ALL_DELETED -> whole(Objects.requireNonNull(was), DELETED);
      case EDITS_BETWEEN -> compared(Objects.requireNonNull(was), Objects.requireNonNull(is));
    };
  }

  /**
   * Returns {@code to}, edited against {@code from}. The words of {@code to} that {@code from} does
   * not have are shown inserted. The words of {@code from} that {@code to} does not have are added
   * as deleted. Each deleted run goes before the token of {@code to} that it stood before.
   *
   * <p>A table, a figure with the same image and a block with a figure are compared by their pieces
   * ({@link EditsOfAnOccurrence#byPieces}).
   */
  Edited compared(Element from, Element to) {
    if (rules.byPieces(from, to)) {
      return pieces(from, to);
    }
    return words(from, to);
  }

  /**
   * Returns {@code to}, edited against {@code from} piece by piece.
   *
   * <ul>
   *   <li>The pieces match by name and by what they say, and those that differ pair if they are
   *       alike. See {@link Pieces}.
   *   <li>A piece that is in both texts and differs gets its edits from {@link #compared}.
   *   <li>A piece that is only in {@code to} is shown inserted whole.
   *   <li>A piece that is only in {@code from} is shown deleted whole, where it stood.
   * </ul>
   */
  private Edited pieces(Element from, Element to) {
    if (TABLE.equals(from.name()) && TABLE.equals(to.name())) {
      // The editor of tables also uses this editor: get it here, not in the constructor.
      return tables.getObject().diff(0, 0, from, to).edited();
    }
    var before = from.children();
    var after = to.children();
    var differing = pieces.differing(before, after, keys(before), keys(after));
    var shown = new Pieces.Shown();
    for (var each : differing) {
      switch (each) {
        case Pieces.Changed(int at, Element was, Element is) -> {
          if (was.name().equals(is.name())
              && rules.figure(was, is) != FigureComparison.BEFORE_AND_AFTER) {
            shown.replace(at, shown(was, is));
          } else {
            shown.delete(at, shown(was, null));
            shown.replace(at, shown(null, is));
          }
        }
        case Pieces.Inserted(int at, Element is) -> shown.replace(at, shown(null, is));
        case Pieces.Deleted(int at, Element was) -> {
          if (!words.keptDeletion(was)) {
            shown.delete(at, shown(was, null));
          }
        }
      }
    }
    return new Edited(Differ.copy(to, shown.of(after)), shown.inserted(), shown.deleted());
  }

  /**
   * Returns what each of {@code pieces} is matched on: its name and its {@link Wording#matched}.
   */
  private List<String> keys(List<Element> pieces) {
    return pieces.stream().map(piece -> piece.name() + ":" + wording.matched(piece)).toList();
  }

  /**
   * Returns {@code to}, edited against {@code from} word by word. The rule replaced-phrase aligns
   * the tokens. A change of spaces alone is not an edit: the rule spaces-are-no-change.
   */
  private Edited words(Element from, Element to) {
    var before = new ArrayList<String>();
    var beforePieces = new ArrayList<Element>();
    wording.collect(from, before, beforePieces);
    var after = new ArrayList<String>();
    var afterPieces = new ArrayList<Element>();
    wording.collect(to, after, afterPieces);
    var beforeSaid = wording.said(before);
    var afterSaid = wording.said(after);
    var edited = new boolean[after.size()];
    var deletedAt = new HashMap<Integer, List<Element>>();
    var inserted = 0;
    var deleted = 0;
    var deltas = rules.replacedPhrase(beforeSaid, afterSaid);
    for (var delta : deltas) {
      var source = delta.getSource();
      var target = delta.getTarget();
      if (noChange(source.getLines()) && noChange(target.getLines())) {
        continue;
      }
      for (var i = 0; i < target.size(); i++) {
        edited[target.getPosition() + i] = true;
      }
      inserted +=
          words(afterSaid, afterPieces, target.getPosition(), target.getPosition() + target.size());
      if (source.size() > 0) {
        deletedAt
            .computeIfAbsent(target.getPosition(), at -> new ArrayList<>())
            .addAll(
                beforePieces.subList(source.getPosition(), source.getPosition() + source.size()));
        deleted +=
            words(
                beforeSaid,
                beforePieces,
                source.getPosition(),
                source.getPosition() + source.size());
      }
    }
    return new Edited(new Runs(wording, INSERTED, edited, deletedAt).shown(to), inserted, deleted);
  }

  /** Returns how many words {@code tokens[from..to)} hold, counting each figure by its rule. */
  private int words(List<String> tokens, List<Element> pieces, int from, int to) {
    var count = 0;
    for (var i = from; i < to; i++) {
      var piece = pieces.get(i);
      if (FIGURE.equals(piece.name())) {
        count +=
            words.wordsOfAFigure(
                WhatCountsAsADifference.figureHasFile(piece),
                wordsOfItsCaptionAndDescription(piece));
      } else if (words.word(tokens.get(i))) {
        count++;
      }
    }
    return count;
  }

  /**
   * Returns {@code element} with every word in it edited {@code edit}, which is {@link #INSERTED}
   * or {@link #DELETED}.
   */
  Edited whole(Element element, String edit) {
    var tokens = new ArrayList<String>();
    var pieces = new ArrayList<Element>();
    wording.collect(element, tokens, pieces);
    var words = words(wording.said(tokens), pieces, 0, tokens.size());
    var marker = INSERTED.equals(edit) ? ONLY_INSERTED : "del";
    if (FIGURE.equals(element.name())) {
      var wrapped = Runs.wrap(edit, only(element, marker));
      return INSERTED.equals(edit) ? new Edited(wrapped, words, 0) : new Edited(wrapped, 0, words);
    }
    var edited = new boolean[tokens.size()];
    Arrays.fill(edited, true);
    var shown = only(new Runs(wording, edit, edited, Map.of()).shown(element), marker);
    return INSERTED.equals(edit) ? new Edited(shown, words, 0) : new Edited(shown, 0, words);
  }

  /**
   * Returns {@code element} with each footnote and each reference to a footnote in it set {@link
   * #ONLY}.
   */
  private static Element only(Element element, String value) {
    if (FOOTNOTE.equals(element.name()) || FOOTNOTE_REF.equals(element.name())) {
      var attributes = new HashMap<>(element.attributes());
      attributes.put(ONLY, value);
      return new Element(element.name(), attributes, element.children(), element.text());
    }
    return Differ.copy(
        element, element.children().stream().map(child -> only(child, value)).toList());
  }

  /**
   * Returns {@code element} with each reference to a footnote that its occurrence did not refer to
   * before set {@link #ONLY}: the words around the reference can be the same. Each occurrence uses
   * the footnotes under it ({@link ShownOccurrence#NOTES}); an occurrence in a cell of a table uses
   * those of the occurrence that holds the table, whose pieces compare the footnotes of the table.
   */
  Element referring(Element element) {
    return referring(element, Set.of(), false);
  }

  private Element referring(Element element, Set<String> enclosing, boolean inTable) {
    if (FOOTNOTE_REF.equals(element.name())) {
      return element.attribute(ONLY) == null && enclosing.contains(element.attribute(HREF))
          ? only(element, ONLY_INSERTED)
          : element;
    }
    if (FOOTNOTES.equals(element.name()) || ElementNames.DELETED.equals(element.name())) {
      return element;
    }
    var inserted =
        Occurrences.eId(element) == null || inTable ? enclosing : insertedFootnotes(element);
    var table = inTable || Occurrences.block(element);
    @Nullable List<Element> children = null;
    for (int i = 0; i < element.children().size(); i++) {
      var child = element.children().get(i);
      var referred = referring(child, inserted, table);
      if (children == null && !referred.equals(child)) {
        children = new ArrayList<>(element.children());
      }
      if (children != null) {
        children.set(i, referred);
      }
    }
    return children == null ? element : Differ.copy(element, children);
  }

  /**
   * Returns the links ({@code #eId}) to the footnotes that the comparison of {@code occurrence}
   * shows inserted. A footnote with the words of a footnote that it does not show inserted is left
   * out: the occurrence referred to these words before.
   */
  private Set<String> insertedFootnotes(Element occurrence) {
    var inserted = new HashMap<String, String>();
    var before = new HashSet<String>();
    for (var child : occurrence.children()) {
      if (child.attribute(ShownOccurrence.NOTES) == null) {
        continue;
      }
      for (var footnote : child.children()) {
        var eId = footnote.attribute(E_ID);
        if (!FOOTNOTE.equals(footnote.name()) || eId == null) {
          continue;
        }
        if (ONLY_INSERTED.equals(footnote.attribute(ONLY))) {
          inserted.put("#" + eId, wording.matched(footnote));
        } else {
          before.add(wording.matched(footnote));
        }
      }
    }
    inserted.values().removeAll(before);
    return inserted.keySet();
  }

  /**
   * An element as a comparison shows it, edited.
   *
   * @param element the element, its words edited
   * @param inserted how many words in it are inserted
   * @param deleted how many words in it are deleted
   */
  @ValueObject
  record Edited(Element element, int inserted, int deleted) {}

  /** Returns whether the rules read {@code tokens}, one side of a change, as empty. */
  private boolean noChange(List<String> tokens) {
    return words.read(new Read.Change(String.join("", tokens))).isEmpty();
  }

  /** Returns how many words the caption and the description of {@code figure} have. */
  private int wordsOfItsCaptionAndDescription(Element figure) {
    var count = 0;
    for (var child : figure.children()) {
      for (var token : wording.said(wording.tokens(child))) {
        if (words.word(token)) {
          count++;
        }
      }
    }
    return count;
  }
}
