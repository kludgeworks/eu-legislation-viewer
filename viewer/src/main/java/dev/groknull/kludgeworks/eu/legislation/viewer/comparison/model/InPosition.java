// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.RowFolds;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Places the displayed edits in the later tree, using the comparison model's occurrence boundaries.
 * The footnotes that a difference copies go where {@link ChangeFootnotes} says.
 */
public final class InPosition {
  private static final String CONTENT = "diff:content";
  private static final String CONTAINER = "diff:container";
  static final String EARLIER = "diff:earlier";

  private InPosition() {}

  /** Returns {@code later} with {@code differences} placed in comparison order. */
  public static Element of(Element later, List<Difference> differences) {
    if (differences.isEmpty()) {
      return later;
    }
    var placement = new Placement(later, differences);
    var result = placement.in(later, Occurrences.eId(later));
    if (!placement.last.isEmpty()) {
      var children = new ArrayList<>(result.children());
      placement.addDeletionsBeforeFootnotes(children, result, placement.last);
      result = Differ.copy(result, children);
    }
    if (placement.placed != differences.size()) {
      throw new IllegalArgumentException("A difference has no place in the later text");
    }
    return placement.notes.in(result);
  }

  private record Change(int number, Difference difference) {
    Element mark(Element element) {
      var attributes = new HashMap<>(element.attributes());
      attributes.put("change", Integer.toString(number));
      attributes.put("changeKind", difference.kind().name().toLowerCase(Locale.ROOT));
      return new Element(element.name(), attributes, element.children(), element.text());
    }
  }

  private static final class Placement {
    private final Element laterRoot;
    private final LaterNotes notes;
    private final Map<String, Change> replacements = new HashMap<>();
    private final Map<String, List<Change>> before = new HashMap<>();
    private final Map<String, List<Change>> after = new HashMap<>();
    private final Map<String, List<Change>> insideEnd = new HashMap<>();
    private final List<Change> last = new ArrayList<>();
    private final Set<String> seen = new HashSet<>();
    private @Nullable Occurrences laterOccurrences;
    private int placed;

    Placement(Element laterRoot, List<Difference> differences) {
      this.laterRoot = laterRoot;
      this.notes = new LaterNotes(laterRoot);
      int number = 0;
      for (var difference : differences) {
        if (difference.kind() == Kind.DELETED && hasFold(difference.shown())) {
          throw new IllegalArgumentException("Expected full shown content for " + difference.eId());
        }
        var change = new Change(++number, difference);
        var stands = difference.where().stands();
        if (difference.kind() != Kind.DELETED) {
          if (replacements.putIfAbsent(difference.eId(), change) != null) {
            throw new IllegalArgumentException("Two replacements for " + difference.eId());
          }
        } else if (stands == null) {
          last.add(change);
        } else {
          var places =
              !stands.after()
                  ? before
                  : stands.eId().equals(difference.where().parent()) ? insideEnd : after;
          places.computeIfAbsent(stands.eId(), _ -> new ArrayList<>()).add(change);
        }
      }
    }

    /** Visits only the live occurrences that a comparison can name. */
    Element in(Element element, @Nullable String eId) {
      var change = eId == null ? null : replacements.get(eId);
      var shown = element;
      if (change != null) {
        var raw =
            change.difference().whole() != null
                ? insertedWhole(element)
                : change.difference().shown();
        boolean whole = !"own".equals(raw.attribute(CONTENT));
        // The rows that a fold stood for come from the later text. A reference in them to a
        // footnote that the difference inserted is marked, as in the rows that the difference has.
        var inserted = hasFold(raw) ? Edits.insertedFootnotes(raw) : Set.<String>of();
        shown =
            raw.attribute(CONTENT) != null
                ? restoreChildren(element, raw, whole, inserted)
                : unfold(element, raw, inserted);
        shown = new ChangeFootnotes(change.number(), whole, notes).in(shown);
        shown = change.mark(shown);
        placed++;
      }
      if (shown.children().isEmpty() && (eId == null || !insideEnd.containsKey(eId))) {
        return shown;
      }
      var children = new ArrayList<Element>();
      for (var child : shown.children()) {
        if (child.name().equals("deleted")
            || child.attribute(EARLIER) != null
            || child.attribute(ChangeFootnotes.COPIED) != null
            || Occurrences.block(child)) {
          children.add(child);
          continue;
        }
        var childId = Occurrences.eId(child);
        if (childId == null || !seen.add(childId)) {
          children.add(in(child, null));
        } else {
          addDeletions(children, shown, before.getOrDefault(childId, List.of()));
          children.add(in(child, childId));
          addDeletions(children, shown, after.getOrDefault(childId, List.of()));
        }
      }
      if (eId != null) {
        addDeletionsBeforeFootnotes(children, shown, insideEnd.getOrDefault(eId, List.of()));
      }
      return children.equals(shown.children()) ? shown : Differ.copy(shown, children);
    }

    private Element insertedWhole(Element element) {
      var shown = Edits.show(null, element).element();
      if (laterOccurrences == null) {
        laterOccurrences = Occurrences.of(laterRoot);
      }
      var referred = laterOccurrences.footnotesOf(element);
      if (referred.isEmpty()) {
        return shown;
      }
      var footnotes = Edits.show(null, Differ.footnotes(referred)).element();
      var children = new ArrayList<>(shown.children());
      children.add(footnotes);
      return Differ.copy(shown, children);
    }

    private void addDeletionsBeforeFootnotes(
        List<Element> children, Element container, List<Change> deletions) {
      if (deletions.isEmpty()) {
        return;
      }
      int at = children.size();
      while (at > 0 && children.get(at - 1).name().equals("footnotes")) {
        at--;
      }
      var added = new ArrayList<Element>();
      addDeletions(added, container, deletions);
      children.addAll(at, added);
    }

    private void addDeletions(List<Element> children, Element container, List<Change> deletions) {
      int start = 0;
      while (start < deletions.size()) {
        var list = deletions.get(start).difference().where().list();
        if (list == null || sameList(container, list)) {
          children.add(deletion(deletions.get(start++)));
          continue;
        }
        var items = new ArrayList<Element>();
        do {
          items.add(deletion(deletions.get(start++)));
        } while (start < deletions.size()
            && sameList(list, deletions.get(start).difference().where().list()));
        children.add(earlier(Differ.copy(list, items)));
      }
    }

    private Element deletion(Change change) {
      placed++;
      var deleted = earlier(change.difference().shown());
      return change.mark(new ChangeFootnotes(change.number(), true, notes).in(deleted));
    }
  }

  /**
   * Restores kept deletions, unfolds folded table rows, and, for an own-content difference,
   * restores the omitted child occurrences. The shown occurrence keeps the later containers.
   * Earlier-only pieces between later pieces are explicitly marked and do not consume a later
   * child.
   */
  private static Element restoreChildren(
      Element later, Element shown, boolean whole, Set<String> inserted) {
    var children = new ArrayList<Element>();
    var edits = new ArrayDeque<>(shown.children());
    var deleted = new ArrayList<Element>();
    var original = later.children().listIterator();
    while (original.hasNext()) {
      var index = original.nextIndex();
      var child = original.next();
      var occurrence = Occurrences.eId(child) != null;
      if (child.name().equals("deleted") || (occurrence && !whole)) {
        children.add(child);
        continue;
      }
      var edited = edits.peekFirst();
      while (edited != null && edited.attribute(EARLIER) != null) {
        deleted.add(edits.removeFirst());
        edited = edits.peekFirst();
      }
      var container = !occurrence && Occurrences.holdsOccurrences(child);
      if (container
          && (edited == null || !Integer.toString(index).equals(edited.attribute(CONTAINER)))) {
        children.add(child);
        continue;
      }
      children.addAll(deleted);
      deleted.clear();
      var matched = edits.removeFirst();
      children.add(
          container || matched.attribute(CONTENT) != null
              ? restoreChildren(child, matched, whole, inserted)
              : unfold(child, matched, inserted));
    }
    children.addAll(deleted);
    children.addAll(edits);
    var attributes = new HashMap<>(shown.attributes());
    attributes.remove(CONTENT);
    attributes.remove(CONTAINER);
    return new Element(shown.name(), attributes, children, shown.text());
  }

  /**
   * Replaces any {@link RowFolds#FOLD} elements in {@code shown} with their rows from {@code
   * later}. A reference in those rows to one of the footnotes {@code inserted} is marked inserted.
   */
  private static Element unfold(Element later, Element shown, Set<String> inserted) {
    if (!hasFold(shown)) {
      return shown;
    }
    var children = new ArrayList<Element>();
    Iterator<Element> original = later.children().iterator();
    for (var child : shown.children()) {
      if (child.attribute(EARLIER) != null || child.attribute(ChangeFootnotes.COPIED) != null) {
        children.add(child);
        continue;
      }
      if (child.name().equals(RowFolds.FOLD)) {
        int count = Integer.parseInt(Objects.requireNonNull(child.attribute("rows")));
        for (int i = 0; i < count; i++) {
          var row = original.next();
          children.add(inserted.isEmpty() ? row : Edits.referring(row, inserted));
        }
        continue;
      }
      children.add(unfold(original.next(), child, inserted));
    }
    return Differ.copy(shown, children);
  }

  private static boolean sameList(Element container, @Nullable Element list) {
    return list != null
        && container.name().equals(list.name())
        && container.attributes().equals(list.attributes());
  }

  private static boolean hasFold(Element element) {
    if (element.name().equals(RowFolds.FOLD)) {
      return true;
    }
    for (var child : element.children()) {
      if (hasFold(child)) {
        return true;
      }
    }
    return false;
  }

  static Element content(Element element, boolean whole) {
    return withAttribute(element, CONTENT, whole ? "whole" : "own");
  }

  static Element container(Element element, int index) {
    return withAttribute(element, CONTAINER, Integer.toString(index));
  }

  static Element earlier(Element element) {
    return withAttribute(element, EARLIER, "true");
  }

  private static Element withAttribute(Element element, String name, String value) {
    var attributes = new HashMap<>(element.attributes());
    attributes.put(name, value);
    return new Element(element.name(), attributes, element.children(), element.text());
  }
}
