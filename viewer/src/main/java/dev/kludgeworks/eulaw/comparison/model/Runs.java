// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.content.AttributeName.V;
import static dev.kludgeworks.eulaw.content.ElementName.T;

import dev.kludgeworks.eulaw.content.AttributeKey;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.Mark;
import dev.kludgeworks.eulaw.content.Written;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Writes the edits of an element as runs: each run of inserted words in {@code diff:ins}, and each
 * run of deleted words in {@code diff:del}, where it stood. It is a walk of the tokens of the
 * element ({@link Wording}). It wraps the tokens in {@code edited} in {@code edit}. It puts the
 * words deleted before a token, from {@code deletedAt}, in {@code diff:del}. {@link Edits} makes
 * one for each element that it edits.
 */
final class Runs implements Wording.Sink {
  private final Wording wording;
  private final Mark edit;
  private final boolean[] edited;
  private final Map<Integer, List<Element>> deletedAt;
  private int next;

  Runs(Wording wording, Mark edit, boolean[] edited, Map<Integer, List<Element>> deletedAt) {
    this.wording = wording;
    this.edit = edit;
    this.edited = edited.clone();
    this.deletedAt = deletedAt;
  }

  @Override
  public List<Element> words(Element t, List<String> words) {
    if (words.isEmpty()) {
      return List.of(t);
    }
    var out = new ArrayList<Element>();
    var run = new StringBuilder();
    var runEdited = false;
    for (var word : words) {
      var deleted = deletedAt.get(next);
      if (deleted != null || edited[next] != runEdited) {
        flush(t, run, runEdited, out);
        runEdited = edited[next];
      }
      if (deleted != null) {
        out.add(wrap(Mark.DEL, deleted));
      }
      run.append(word);
      next++;
    }
    flush(t, run, runEdited, out);
    return out;
  }

  @Override
  public List<Element> token(Element element, String said, boolean editable) {
    var out = deletedBefore();
    out.add(editable && edited[next] ? wrap(edit, element) : element);
    next++;
    return out;
  }

  @Override
  public List<Element> figure(Element element) {
    var out = deletedBefore();
    out.add(edited[next] ? wrap(edit, element) : element);
    next++;
    return out;
  }

  @Override
  public Wording.QuotationMark quotationMark(String mark) {
    if (mark.isEmpty()) {
      return Wording.QuotationMark.NONE;
    }
    var before = deletedBefore();
    var shown = edited[next] ? wrap(edit, text(null, mark)) : null;
    next++;
    return new Wording.QuotationMark(before, shown);
  }

  /** Returns the words deleted after the last token. They go at the end of the edited element. */
  List<Element> deleted() {
    var deleted = deletedAt.get(next);
    return deleted == null ? List.of() : List.of(wrap(Mark.DEL, deleted));
  }

  private List<Element> deletedBefore() {
    var out = new ArrayList<Element>();
    var deleted = deletedAt.get(next);
    if (deleted != null) {
      out.add(wrap(Mark.DEL, deleted));
    }
    return out;
  }

  private void flush(Element t, StringBuilder run, boolean runEdited, List<Element> out) {
    if (run.isEmpty()) {
      return;
    }
    var piece = text(t, run.toString());
    out.add(runEdited ? wrap(edit, piece) : piece);
    run.setLength(0);
  }

  /**
   * Returns a {@code t} that says {@code v}, with the other attributes of {@code like}. If {@code
   * like} is null, it has no other attributes.
   */
  static Element text(@Nullable Element like, String v) {
    var attributes =
        new HashMap<AttributeKey, Written>(like == null ? Map.of() : like.attributes());
    attributes.put(V, new Written(v));
    return new Element(T, attributes, List.of(), "");
  }

  static Element wrap(Mark edit, Element element) {
    return new Element(edit, Map.of(), List.of(element), "");
  }

  /**
   * Returns {@code pieces} in {@code edit}. The words of a run of {@code t} with the same other
   * attributes join into one {@code t}.
   */
  private static Element wrap(Mark edit, List<Element> pieces) {
    var joined = new ArrayList<Element>();
    for (var piece : pieces) {
      var last = joined.isEmpty() ? null : joined.getLast();
      if (last != null
          && last.name() == T
          && piece.name() == T
          && others(last).equals(others(piece))) {
        joined.set(joined.size() - 1, text(last, last.attribute(V) + piece.attribute(V)));
      } else {
        joined.add(piece);
      }
    }
    return new Element(edit, Map.of(), joined, "");
  }

  /** Returns the attributes of {@code t} other than its words. */
  private static Map<AttributeKey, Written> others(Element t) {
    var others = new HashMap<>(t.attributes());
    others.remove(V);
    return others;
  }

  /**
   * Returns {@code element} with the tokens in {@code edited} wrapped in {@code edit}, and the
   * deleted words added. Call it one time for each of these runs.
   */
  Element shown(Element element) {
    var walked = wording.walk(element, this);
    // The element is the last in its place. A walk can put something before it, for example the
    // words deleted before the opening quotation mark of a quote. Keep these in the element.
    var shown = walked.getLast();
    var children = new ArrayList<>(walked.subList(0, walked.size() - 1));
    children.addAll(shown.children());
    children.addAll(deleted());
    return Differ.copy(shown, children);
  }
}
