// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * The footnotes of the later text, where the later text has them: at its end, at the end of an
 * annex, or under a table. A footnote shows one time. When a difference copies a footnote that the
 * later text has, the footnote shows here with the edits of the difference, and not in the
 * difference.
 *
 * <p>The footnotes of a kept deletion, of an earlier-only block and those that a difference copies
 * are not footnotes of the later text.
 */
final class LaterNotes {
  private final Map<String, Element> notes = new HashMap<>();
  private final Map<String, Element> received = new HashMap<>();

  LaterNotes(Element later) {
    collect(later);
  }

  private void collect(Element element) {
    if (outside(element)) {
      return;
    }
    if (element.name().equals("footnotes")) {
      for (var note : element.children()) {
        var eId = note.attribute("eId");
        if (note.name().equals("footnote") && eId != null) {
          notes.put(eId, note);
        }
      }
      return;
    }
    element.children().forEach(this::collect);
  }

  /**
   * Takes {@code note}, the copy that a difference has of the footnote {@code eId}. Returns false
   * if the later text does not have that footnote. If two differences copy the footnote, the first
   * copy with an edit stays.
   */
  boolean receive(String eId, Element note) {
    var original = notes.get(eId);
    if (original == null) {
      return false;
    }
    var before = received.get(eId);
    if (before == null || (before.equals(original) && !note.equals(original))) {
      received.put(eId, note);
    }
    return true;
  }

  /** Returns {@code tree} with each footnote that a difference copied shown as it copied it. */
  Element in(Element tree) {
    return received.isEmpty() ? tree : place(tree);
  }

  private Element place(Element element) {
    if (outside(element)) {
      return element;
    }
    var footnotes = element.name().equals("footnotes");
    var children = new ArrayList<Element>(element.children().size());
    for (var child : element.children()) {
      var eId = child.attribute("eId");
      var copy = footnotes && child.name().equals("footnote") ? received.get(eId) : null;
      children.add(copy != null ? copy : footnotes ? child : place(child));
    }
    return children.equals(element.children()) ? element : Differ.copy(element, children);
  }

  private static boolean outside(Element element) {
    return element.name().equals("deleted")
        || element.name().equals("diff:del")
        || element.attribute(InPosition.EARLIER) != null
        || element.attribute(ChangeFootnotes.COPIED) != null;
  }
}
