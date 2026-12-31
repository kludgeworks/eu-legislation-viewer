// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.content.AttributeName.E_ID;
import static dev.kludgeworks.eulaw.content.AttributeName.HREF;
import static dev.kludgeworks.eulaw.content.ElementName.DELETED;
import static dev.kludgeworks.eulaw.content.ElementName.FOOTNOTE;
import static dev.kludgeworks.eulaw.content.ElementName.FOOTNOTES;
import static dev.kludgeworks.eulaw.content.ElementName.FOOTNOTE_REF;

import dev.kludgeworks.eulaw.content.AttributeKey;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.Mark;
import dev.kludgeworks.eulaw.content.MarkAttribute;
import dev.kludgeworks.eulaw.content.OnlyIn;
import dev.kludgeworks.eulaw.content.Written;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * Puts each footnote that a difference copies in one place.
 *
 * <ul>
 *   <li>A copied footnote that the later text has goes to the later text. {@link LaterNotes} shows
 *       it where the later text has it, with the mark that is true of the footnote. The references
 *       in the difference go to it there.
 *   <li>A removed footnote (of removed words, of a deleted provision or of an earlier-only block)
 *       with the same words as a footnote of the later text does not show. The removed references
 *       go to that footnote of the later text.
 *   <li>Any other removed footnote stays with the difference. It gets a local id ({@code
 *       note-change-N-k}), and the references in the difference go to that id. If no reference goes
 *       to it, it does not show.
 * </ul>
 */
final class ChangeFootnotes {
  private final int change;
  private final boolean whole;
  private final LaterNotes later;
  private int next;

  // The type says that the keys compare by identity. Error Prone IdentityHashMapUsage asks for it.
  @SuppressWarnings("PMD.LooseCoupling")
  private final IdentityHashMap<Element, String> anchors = new IdentityHashMap<>();

  private final Set<Element> moved = Collections.newSetFromMap(new IdentityHashMap<>());
  private final Set<String> used = new HashSet<>();

  @ValueObject
  private record Reference(String href, boolean earlier) {}

  /**
   * @param whole whether the difference shows the occurrences in it
   * @param later the footnotes of the later text, which receive the copied footnotes that it has
   */
  ChangeFootnotes(int change, boolean whole, LaterNotes later) {
    this.change = change;
    this.whole = whole;
    this.later = later;
  }

  Element placed(Element element) {
    var placed = Objects.requireNonNull(in(element, true, false, Map.of()));
    return anchors.values().stream().allMatch(anchor -> used.contains("#" + anchor))
        ? placed
        : Objects.requireNonNull(withoutUnused(placed));
  }

  /** Returns {@code element} without the local footnotes that no reference goes to. */
  private @Nullable Element withoutUnused(Element element) {
    var id = element.attribute(MarkAttribute.NOTE_ID);
    if (id != null && !used.contains("#" + id)) {
      return null;
    }
    if (element.name() == DELETED || element.name() == FOOTNOTE_REF) {
      return element;
    }
    var children = new ArrayList<Element>(element.children().size());
    var changed = false;
    for (var child : element.children()) {
      var kept = withoutUnused(child);
      changed |= !child.equals(kept);
      if (kept != null) {
        children.add(kept);
      }
    }
    if (!changed) {
      return element;
    }
    return element.name() == FOOTNOTES && children.isEmpty()
        ? null
        : Differ.copy(element, children);
  }

  /** Returns {@code element} with its footnotes put in place, or null if nothing of it stays. */
  private @Nullable Element in(
      Element element, boolean root, boolean earlier, Map<Reference, String> enclosing) {
    if (element.name() == DELETED) {
      return element;
    }
    if (!root
        && !whole
        && Occurrences.eId(element) != null
        && element.attribute(MarkAttribute.EARLIER) == null) {
      return element;
    }
    boolean removed =
        earlier
            || element.attribute(MarkAttribute.EARLIER) != null
            || element.name() == Mark.DEL
            || element.attribute(OnlyIn.KEY) == OnlyIn.EARLIER;
    var local = localReferences(element, removed, enclosing);
    var link = element.name() == FOOTNOTE_REF ? element.attribute(HREF) : null;
    if (link != null) {
      var resolved = local.get(new Reference(link, removed));
      if (resolved == null && removed) {
        resolved = local.get(new Reference(link, false));
      }
      if (resolved != null) {
        used.add(resolved);
      }
      return withAttribute(element, MarkAttribute.NOTE_HREF, resolved);
    }
    // A footnote of the later text can be in a copy and in the text: only the copy moves.
    boolean copies =
        element.name() == FOOTNOTES && (removed || element.attribute(MarkAttribute.NOTES) != null);
    var children = new ArrayList<Element>(element.children().size());
    for (var child : element.children()) {
      if (copies && moved.contains(child)) {
        continue;
      }
      var placed = in(child, false, removed, local);
      if (placed != null) {
        children.add(placed);
      }
    }
    if (element.name() == FOOTNOTES
        && children.isEmpty()
        && (element.attribute(MarkAttribute.NOTES) != null || !element.children().isEmpty())) {
      return null;
    }
    var scoped = children.equals(element.children()) ? element : Differ.copy(element, children);
    return withAttribute(scoped, MarkAttribute.NOTE_ID, anchors.get(element));
  }

  private Map<Reference, String> localReferences(
      Element element, boolean earlier, Map<Reference, String> enclosing) {
    @Nullable Map<Reference, String> local = null;
    for (var child : element.children()) {
      boolean copied = child.attribute(MarkAttribute.NOTES) != null;
      boolean scopedFootnotes =
          copied
              || (child.name() == FOOTNOTES
                  && (earlier || child.attribute(MarkAttribute.EARLIER) != null));
      if (!scopedFootnotes) {
        continue;
      }
      for (var note : child.children()) {
        var eId = note.attribute(E_ID);
        if (note.name() != FOOTNOTE || eId == null) {
          continue;
        }
        var removed =
            earlier
                || child.attribute(MarkAttribute.EARLIER) != null
                || note.attribute(MarkAttribute.EARLIER) != null
                || note.attribute(OnlyIn.KEY) == OnlyIn.EARLIER;
        if (copied && !removed && later.receive(eId, note)) {
          moved.add(note);
          continue;
        }
        if (local == null) {
          local = new HashMap<>(enclosing);
        }
        var same = removed ? later.sameWords(eId, note) : null;
        if (same != null) {
          moved.add(note);
          local.put(new Reference("#" + eId, true), "#" + same);
          continue;
        }
        var anchor = "note-change-" + change + "-" + ++next;
        anchors.put(note, anchor);
        local.put(new Reference("#" + eId, removed), "#" + anchor);
      }
    }
    return local == null ? enclosing : local;
  }

  private static Element withAttribute(Element element, AttributeKey name, @Nullable String value) {
    if (value == null) {
      return element;
    }
    var attributes = new HashMap<>(element.attributes());
    attributes.put(name, new Written(value));
    return new Element(element.name(), attributes, element.children(), element.text());
  }
}
