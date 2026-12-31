// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.content.AttributeName.E_ID;
import static dev.kludgeworks.eulaw.content.ElementName.DELETED;
import static dev.kludgeworks.eulaw.content.ElementName.FOOTNOTE;
import static dev.kludgeworks.eulaw.content.ElementName.FOOTNOTES;

import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.Mark;
import dev.kludgeworks.eulaw.content.MarkAttribute;
import dev.kludgeworks.eulaw.content.OnlyIn;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * The footnotes of the later text, where the later text has them: at its end, at the end of an
 * annex, or under a table. Each shows one time, there, with the mark of what is true of that
 * footnote between the two texts:
 *
 * <ul>
 *   <li>If the footnote comparison of a difference pairs the footnote with a footnote of the
 *       earlier text that has other words, the footnote shows with the edits of its words.
 *   <li>If not, and the earlier text has a footnote with the same words ({@link Wording#matched}),
 *       the footnote has no mark. The eId and the place of that footnote are not important.
 *   <li>If not, the footnote is inserted ({@link dev.kludgeworks.eulaw.content.OnlyIn}).
 * </ul>
 *
 * <p>The mark of a provision that refers to a footnote is not the mark of the footnote. For
 * example, a provision that an act inserted can refer to a footnote that the earlier text has.
 *
 * <p>A removed footnote (of removed words or of a deleted provision) with the same words as a
 * footnote of the later text is that footnote. See {@link #sameWords}.
 *
 * <p>The footnotes of a kept deletion, of an earlier-only block and those that a difference copies
 * are not footnotes of the later text.
 */
final class LaterNotes {
  private final Edits edits;
  private final Wording wording;
  private final Map<String, Element> notes = new LinkedHashMap<>();
  private final Map<String, String> byWords = new HashMap<>();
  private final Map<String, String> words = new HashMap<>();
  private final Set<String> earlierWords = new HashSet<>();
  private final Map<String, Element> edited = new HashMap<>();
  private final Map<String, Element> shown = new HashMap<>();

  LaterNotes(Edits edits, Wording wording, Element earlier, Element later) {
    this.edits = edits;
    this.wording = wording;
    collect(later, notes);
    for (var note : notes.entrySet()) {
      byWords.putIfAbsent(wordsOf(note.getKey(), note.getValue()), note.getKey());
    }
    var before = new LinkedHashMap<String, Element>();
    collect(earlier, before);
    before.values().forEach(note -> earlierWords.add(wording.matched(note)));
  }

  private static void collect(Element element, Map<String, Element> found) {
    if (outside(element)) {
      return;
    }
    if (element.name() == FOOTNOTES) {
      for (var note : element.children()) {
        var eId = note.attribute(E_ID);
        if (eId != null && note.name() == FOOTNOTE) {
          found.putIfAbsent(eId, note);
        }
      }
      return;
    }
    element.children().forEach(child -> collect(child, found));
  }

  private String wordsOf(String eId, Element note) {
    return words.computeIfAbsent(eId, _ -> wording.matched(note));
  }

  /**
   * Takes {@code note}, the copy that the footnote comparison of a difference has of the footnote
   * {@code eId}. Returns false if the later text does not have that footnote. A copy with edits of
   * its words pairs the footnote with a footnote of the earlier text that has other words. If two
   * differences have such a copy, the first stays.
   */
  boolean receive(String eId, Element note) {
    if (!notes.containsKey(eId)) {
      return false;
    }
    if (note.attribute(OnlyIn.KEY) == null && hasEdits(note)) {
      edited.putIfAbsent(eId, note);
    }
    return true;
  }

  /**
   * Returns the eId of the footnote of the later text that has the words of {@code removed}, a
   * footnote {@code eId} of the earlier text as a difference shows it removed. The footnote of the
   * later text with the same eId comes first, then the first in the order of the text. Returns null
   * if the later text has no footnote with these words.
   */
  @Nullable String sameWords(String eId, Element removed) {
    var said = wording.matched(earlierWords(removed));
    var same = notes.get(eId);
    if (same != null && wordsOf(eId, same).equals(said)) {
      return eId;
    }
    return byWords.get(said);
  }

  /** Returns {@code tree} with each footnote of the later text shown with its mark. */
  Element in(Element tree) {
    if (outside(tree)) {
      return tree;
    }
    var footnotes = tree.name() == FOOTNOTES;
    var children = new ArrayList<Element>(tree.children().size());
    var changed = false;
    for (var child : tree.children()) {
      var eId = child.attribute(E_ID);
      Element placed;
      if (footnotes) {
        placed =
            child.name() == FOOTNOTE && eId != null && notes.containsKey(eId) ? shown(eId) : child;
      } else {
        placed = in(child);
      }
      changed |= !placed.equals(child);
      children.add(placed);
    }
    return changed ? Differ.copy(tree, children) : tree;
  }

  private Element shown(String eId) {
    return shown.computeIfAbsent(eId, this::mark);
  }

  private Element mark(String eId) {
    var pair = edited.get(eId);
    if (pair != null) {
      return pair;
    }
    var note = Objects.requireNonNull(notes.get(eId));
    return earlierWords.contains(wordsOf(eId, note)) ? note : edits.whole(note, Mark.INS).element();
  }

  private static boolean hasEdits(Element element) {
    for (var child : element.children()) {
      if (child.name() == Mark.INS || child.name() == Mark.DEL || hasEdits(child)) {
        return true;
      }
    }
    return false;
  }

  /** Returns {@code element} as the earlier text has it: without inserted words. */
  private static Element earlierWords(Element element) {
    var children = new ArrayList<Element>(element.children().size());
    for (var child : element.children()) {
      if (child.name() == Mark.INS) {
        continue;
      }
      if (child.name() == Mark.DEL) {
        child.children().forEach(deleted -> children.add(earlierWords(deleted)));
        continue;
      }
      children.add(earlierWords(child));
    }
    return Differ.copy(element, children);
  }

  private static boolean outside(Element element) {
    return element.name() == DELETED
        || element.name() == Mark.DEL
        || element.attribute(MarkAttribute.EARLIER) != null
        || element.attribute(MarkAttribute.NOTES) != null;
  }
}
