// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.FigureComparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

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

  private Edits() {}

  /**
   * Returns the text with its edits, as the rule what-the-edits-show decides.
   *
   * @param was the text as the earlier text has it. Null if only the later text has it.
   * @param is the text as the later text has it. Null if only the earlier text has it.
   */
  static Edited show(@Nullable Element was, @Nullable Element is) {
    return switch (WhatCountsAsADifference.whatTheEditsShow(was != null, is != null)) {
      case ALL_INSERTED -> all(Objects.requireNonNull(is), INSERTED);
      case ALL_DELETED -> all(Objects.requireNonNull(was), DELETED);
      case EDITS_BETWEEN -> between(Objects.requireNonNull(was), Objects.requireNonNull(is));
    };
  }

  /**
   * Returns {@code to}, edited against {@code from}. The words of {@code to} that {@code from} does
   * not have are shown inserted. The words of {@code from} that {@code to} does not have are added
   * as deleted. Each deleted run goes before the token of {@code to} that it stood before.
   *
   * <p>A table is compared by its pieces: the rule table-row-by-row.
   */
  static Edited between(Element from, Element to) {
    if (HowTwoTextsPair.tableRowByRow(from, to)
        || WhatCountsAsADifference.imageShowsBeforeAndAfter(from, to) == FigureComparison.BY_PIECES
        || WhatCountsAsADifference.blockWithAFigureComparesByItsPieces(from, to)) {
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
   *   <li>A piece that is in both texts and differs gets its edits from {@link #between}.
   *   <li>A piece that is only in {@code to} is shown inserted whole.
   *   <li>A piece that is only in {@code from} is shown deleted whole, where it stood.
   * </ul>
   */
  private static Edited pieces(Element from, Element to) {
    if ("table".equals(from.name()) && "table".equals(to.name())) {
      return Tables.diff(0, 0, from, to).edited();
    }
    var before = from.children();
    var after = to.children();
    var differing = Pieces.differing(before, after, keys(before), keys(after));
    var shown = new Pieces.Shown();
    for (var each : differing) {
      switch (each) {
        case Pieces.Changed(int at, Element was, Element is) -> {
          if (was.name().equals(is.name())
              && WhatCountsAsADifference.imageShowsBeforeAndAfter(was, is)
                  != FigureComparison.BEFORE_AND_AFTER) {
            shown.replace(at, show(was, is));
          } else {
            shown.delete(at, show(was, null));
            shown.replace(at, show(null, is));
          }
        }
        case Pieces.Inserted(int at, Element is) -> shown.replace(at, show(null, is));
        case Pieces.Deleted(int at, Element was) -> {
          if (!WhatCountsAsADifference.keptDeletionIsNotWords(was)) {
            shown.delete(at, show(was, null));
          }
        }
      }
    }
    return new Edited(Differ.copy(to, shown.of(after)), shown.inserted(), shown.deleted());
  }

  /** Returns what each of {@code pieces} is matched on: its name and its {@link Wording#key}. */
  private static List<String> keys(List<Element> pieces) {
    return pieces.stream().map(piece -> piece.name() + ":" + Wording.key(piece)).toList();
  }

  /**
   * Returns {@code to}, edited against {@code from} word by word. The rule replaced-phrase aligns
   * the tokens. A change of spaces alone is not a change.
   */
  private static Edited words(Element from, Element to) {
    var before = new ArrayList<String>();
    var beforePieces = new ArrayList<Element>();
    Wording.collect(from, before, beforePieces);
    var after = new ArrayList<String>();
    var afterPieces = new ArrayList<Element>();
    Wording.collect(to, after, afterPieces);
    var beforeSaid = Wording.said(before);
    var afterSaid = Wording.said(after);
    var edited = new boolean[after.size()];
    var deletedAt = new HashMap<Integer, List<Element>>();
    var inserted = 0;
    var deleted = 0;
    var deltas = WhatCountsAsADifference.replacedPhrase(beforeSaid, afterSaid);
    for (var delta : deltas) {
      var source = delta.getSource();
      var target = delta.getTarget();
      if (spaces(source.getLines()) && spaces(target.getLines())) {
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
    return new Edited(Runs.edited(to, INSERTED, edited, deletedAt), inserted, deleted);
  }

  /**
   * Returns {@code element} with every word in it edited {@code edit}, which is {@link #INSERTED}
   * or {@link #DELETED}.
   */
  static Edited all(Element element, String edit) {
    var tokens = new ArrayList<String>();
    var pieces = new ArrayList<Element>();
    Wording.collect(element, tokens, pieces);
    var words = words(Wording.said(tokens), pieces, 0, tokens.size());
    var marker = edit.equals(INSERTED) ? "ins" : "del";
    if (element.name().equals("figure")) {
      var wrapped = Runs.wrap(edit, only(element, marker));
      return edit.equals(INSERTED) ? new Edited(wrapped, words, 0) : new Edited(wrapped, 0, words);
    }
    var edited = new boolean[tokens.size()];
    Arrays.fill(edited, true);
    var shown = only(Runs.edited(element, edit, edited, Map.of()), marker);
    return edit.equals(INSERTED) ? new Edited(shown, words, 0) : new Edited(shown, 0, words);
  }

  /**
   * Returns {@code element} with each footnote and each reference to a footnote in it set {@link
   * #ONLY}.
   */
  private static Element only(Element element, String value) {
    if (element.name().equals("footnote") || element.name().equals("footnoteRef")) {
      var attributes = new HashMap<>(element.attributes());
      attributes.put(ONLY, value);
      return new Element(element.name(), attributes, element.children(), element.text());
    }
    return Differ.copy(
        element, element.children().stream().map(child -> only(child, value)).toList());
  }

  /**
   * Returns {@code element} with each reference to a footnote that its occurrence did not refer to
   * before set {@link #ONLY}. The footnote comparison of an occurrence ({@link
   * ChangeFootnotes#COPIED}) shows such a footnote inserted. The reference is then only in the
   * later text also, although the words around it can be the same. For example, point 4.3.5.1 of
   * Annex I of 692/2008 of 1 July 2013 refers to the new footnote "OJ L 194, 26.7.2011, p. 19."
   * after words that did not change.
   *
   * <p>A reference to a footnote that its occurrence referred to before keeps no mark. The
   * footnotes of a table are compared as pieces of the table, and a footnote that a piece shows
   * inserted is not a footnote that the occurrence did not refer to. An occurrence in {@code
   * element} has the footnote comparison of its own. An occurrence in a cell of a table is part of
   * the block of the occurrence that holds the table, so it has the footnote comparison of that
   * occurrence.
   */
  static Element referring(Element element) {
    return referring(element, Set.of(), false);
  }

  private static Element referring(Element element, Set<String> enclosing, boolean inTable) {
    if (element.name().equals("footnoteRef")) {
      return element.attribute(ONLY) == null && enclosing.contains(element.attribute("href"))
          ? only(element, "ins")
          : element;
    }
    if (element.name().equals("footnotes") || element.name().equals("deleted")) {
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
   * Returns the links ({@code #eId}) to the footnotes that the footnote comparison of the
   * occurrence {@code occurrence} shows inserted. A footnote with the same words as a footnote that
   * the comparison does not show inserted is not one of them: the occurrence referred to these
   * words before. For example, point 2.1 of the addendum in Appendix 4 to Annex I of 692/2008 of 19
   * June 2011 refers to two footnotes that say "Delete where not applicable …". The comparison with
   * 31 July 2008 shows one of them inserted, but the point referred to these words before.
   */
  private static Set<String> insertedFootnotes(Element occurrence) {
    var inserted = new HashMap<String, String>();
    var before = new HashSet<String>();
    for (var child : occurrence.children()) {
      if (child.attribute(ChangeFootnotes.COPIED) == null) {
        continue;
      }
      for (var footnote : child.children()) {
        var eId = footnote.attribute("eId");
        if (!footnote.name().equals("footnote") || eId == null) {
          continue;
        }
        if ("ins".equals(footnote.attribute(ONLY))) {
          inserted.put("#" + eId, Wording.key(footnote));
        } else {
          before.add(Wording.key(footnote));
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
  record Edited(Element element, int inserted, int deleted) {}

  private static boolean spaces(List<String> tokens) {
    return tokens.stream().allMatch(String::isBlank);
  }

  /** Returns how many words {@code tokens[from..to)} hold, counting each figure by its rule. */
  private static int words(List<String> tokens, List<Element> pieces, int from, int to) {
    var count = 0;
    for (var i = from; i < to; i++) {
      var piece = pieces.get(i);
      if (piece.name().equals("figure")) {
        count +=
            WhatCountsAsADifference.wordsOfAFigure(
                WhatCountsAsADifference.figureHasFile(piece),
                wordsOfItsCaptionAndDescription(piece));
      } else if (WhatCountsAsADifference.whatAWordIs(tokens.get(i))) {
        count++;
      }
    }
    return count;
  }

  /** Returns how many words the caption and the description of {@code figure} have. */
  private static int wordsOfItsCaptionAndDescription(Element figure) {
    var words = 0;
    for (var child : figure.children()) {
      for (var token : Wording.said(Wording.tokens(child))) {
        if (WhatCountsAsADifference.whatAWordIs(token)) {
          words++;
        }
      }
    }
    return words;
  }
}
