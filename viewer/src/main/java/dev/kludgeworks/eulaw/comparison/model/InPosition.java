// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.content.ElementName.DELETED;
import static dev.kludgeworks.eulaw.content.ElementName.FOOTNOTES;

import dev.kludgeworks.eulaw.comparison.Difference;
import dev.kludgeworks.eulaw.comparison.Difference.Kind;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.Mark;
import dev.kludgeworks.eulaw.content.MarkAttribute;
import dev.kludgeworks.eulaw.content.MarkChoice;
import dev.kludgeworks.eulaw.content.Marked;
import dev.kludgeworks.eulaw.content.Tagging;
import dev.kludgeworks.eulaw.content.Written;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Places the displayed edits in the later tree, using the comparison model's occurrence boundaries.
 * The footnotes that a difference copies go where {@link ChangeFootnotes} says.
 */
@Service
public class InPosition {
  private final Edits edits;
  private final Wording wording;

  InPosition(Edits edits, Wording wording) {
    this.edits = edits;
    this.wording = wording;
  }

  /**
   * Returns {@code later} with {@code differences} placed in comparison order. {@code earlier} is
   * the text that the differences compare {@code later} with. It tells which footnotes of {@code
   * later} are new.
   */
  public Element of(Element earlier, Element later, List<Difference> differences) {
    if (differences.isEmpty()) {
      return later;
    }
    var placement = new Placement(edits, wording, earlier, later, differences);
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

  @ValueObject
  private record Change(int number, Difference difference) {
    Element mark(Element element) {
      var attributes = new HashMap<>(element.attributes());
      attributes.put(MarkAttribute.CHANGE, new Written(Integer.toString(number)));
      attributes.put(
          MarkAttribute.CHANGE_KIND,
          new Written(difference.kind().name().toLowerCase(Locale.ROOT)));
      return new Element(element.name(), attributes, element.children(), element.text());
    }
  }

  private static final class Placement {
    private final Edits edits;
    private final Element laterRoot;
    private final Element earlierRoot;
    private final LaterNotes notes;
    private final Map<String, Change> replacements = new HashMap<>();
    private final Map<String, List<Change>> before = new HashMap<>();
    private final Map<String, List<Change>> after = new HashMap<>();
    private final Map<String, List<Change>> insideEnd = new HashMap<>();
    private final List<Change> last = new ArrayList<>();
    private final Set<String> seen = new HashSet<>();
    private @Nullable Occurrences laterOccurrences;
    private @Nullable Occurrences earlierOccurrences;
    private int placed;

    Placement(
        Edits edits,
        Wording wording,
        Element earlier,
        Element laterRoot,
        List<Difference> differences) {
      this.edits = edits;
      this.laterRoot = laterRoot;
      this.earlierRoot = earlier;
      this.notes = new LaterNotes(edits, wording, earlier, laterRoot);
      int number = 0;
      for (var difference : differences) {
        if (difference.kind() == Kind.DELETED && hasFold(difference.shown())) {
          throw new IllegalArgumentException("Expected full shown content for " + difference.eId());
        }
        var change = new Change(++number, difference);
        if (difference.kind() == Kind.DELETED) {
          placeDeletion(change);
        } else if (replacements.putIfAbsent(difference.eId(), change) != null) {
          throw new IllegalArgumentException("Two replacements for " + difference.eId());
        }
      }
    }

    /** Keeps the deletion {@code change} for the place where its occurrence stood. */
    private void placeDeletion(Change change) {
      var where = change.difference().where();
      var stands = where.stands();
      if (stands == null) {
        last.add(change);
        return;
      }
      var places =
          stands.after() ? (stands.eId().equals(where.parent()) ? insideEnd : after) : before;
      places.computeIfAbsent(stands.eId(), _ -> new ArrayList<>()).add(change);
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
        boolean whole = raw.attribute(Marked.KEY) != Marked.OWN;
        shown =
            raw.attribute(Marked.KEY) != null
                ? restoreChildren(element, raw, whole, whole || eId == null ? null : earlier(eId))
                : unfold(element, raw);
        if (hasFold(raw)) {
          // The rows that a fold stood for come from the later text. Their references get the
          // marks that the full difference gives them.
          shown = edits.referring(shown);
        }
        shown = new ChangeFootnotes(change.number(), whole, notes).placed(shown);
        shown = change.mark(shown);
        placed++;
      }
      if (shown.children().isEmpty() && (eId == null || !insideEnd.containsKey(eId))) {
        return shown;
      }
      var children = new ArrayList<Element>();
      for (var child : shown.children()) {
        if (child.name() == DELETED
            || child.attribute(MarkAttribute.EARLIER) != null
            || child.attribute(MarkAttribute.NOTES) != null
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

    /** Returns the occurrence {@code eId} of the earlier text, or null if it has none. */
    private @Nullable Element earlier(String eId) {
      if (earlierOccurrences == null) {
        earlierOccurrences = Occurrences.of(earlierRoot, Tagging.none());
      }
      var occurrence = earlierOccurrences.byEId().get(eId);
      return occurrence == null ? null : occurrence.element();
    }

    private Element insertedWhole(Element element) {
      var shown = edits.shown(null, element).element();
      if (laterOccurrences == null) {
        laterOccurrences = Occurrences.of(laterRoot, Tagging.none());
      }
      var referred = laterOccurrences.footnotesOf(element);
      if (referred.isEmpty()) {
        return shown;
      }
      var footnotes = edits.shown(null, Differ.footnotes(referred)).element();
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
      while (at > 0 && children.get(at - 1).name() == FOOTNOTES) {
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
        children.add(ShownOccurrence.earlier(Differ.copy(list, items)));
      }
    }

    private Element deletion(Change change) {
      placed++;
      var deleted = ShownOccurrence.earlier(change.difference().shown());
      return change.mark(new ChangeFootnotes(change.number(), true, notes).placed(deleted));
    }
  }

  /**
   * Restores kept deletions, unfolds folded table rows, and, for an own-content difference,
   * restores the omitted child occurrences. The shown occurrence keeps the later containers.
   * Earlier-only pieces between later pieces are explicitly marked and do not consume a later
   * child. A deleted block stands before or after a child occurrence as in {@code earlier}, the
   * earlier occurrence of an own-content difference.
   */
  private static Element restoreChildren(
      Element later, Element shown, boolean whole, @Nullable Element earlier) {
    var children = new ArrayList<Element>();
    var edits = new ArrayDeque<>(shown.children());
    var deleted = new ArrayList<Element>();
    var original = later.children().listIterator();
    while (original.hasNext()) {
      var index = original.nextIndex();
      var child = original.next();
      var occurrence = Occurrences.eId(child) != null;
      var edited = edits.peekFirst();
      while (edited != null && edited.attribute(MarkAttribute.EARLIER) != null) {
        deleted.add(edits.removeFirst());
        edited = edits.peekFirst();
      }
      if (child.name() == DELETED) {
        children.add(child);
        continue;
      }
      if (occurrence && !whole) {
        var standing =
            earlier == null
                ? OptionalInt.empty()
                : Occurrences.blocksBefore(earlier, Objects.requireNonNull(Occurrences.eId(child)));
        var before = deleted.stream().filter(block -> standsBefore(block, standing)).toList();
        children.addAll(before);
        deleted.removeAll(before);
        children.add(child);
        continue;
      }
      var container = !occurrence && Occurrences.holdsOccurrences(child);
      if (container
          && (edited == null
              || !Integer.toString(index).equals(edited.attribute(MarkAttribute.CONTAINER)))) {
        children.add(child);
        continue;
      }
      children.addAll(deleted);
      deleted.clear();
      var matched = edits.removeFirst();
      children.add(
          container || matched.attribute(Marked.KEY) != null
              ? restoreChildren(child, matched, whole, container ? earlier : null)
              : unfold(child, matched));
    }
    children.addAll(deleted);
    children.addAll(edits);
    children.replaceAll(InPosition::withoutPosition);
    var attributes = new HashMap<>(shown.attributes());
    attributes.remove(MarkChoice.CONTENT);
    attributes.remove(MarkAttribute.CONTAINER);
    return new Element(shown.name(), attributes, children, shown.text());
  }

  /**
   * Returns whether the deleted {@code block} stood before a child occurrence that has {@code
   * standing} own blocks before it in the earlier occurrence. A block with no known position stands
   * before it.
   */
  private static boolean standsBefore(Element block, OptionalInt standing) {
    var was = block.attribute(MarkAttribute.WAS);
    return was == null || standing.isEmpty() || Integer.parseInt(was) < standing.getAsInt();
  }

  private static Element withoutPosition(Element element) {
    if (element.attribute(MarkAttribute.WAS) == null) {
      return element;
    }
    var attributes = new HashMap<>(element.attributes());
    attributes.remove(MarkAttribute.WAS);
    return new Element(element.name(), attributes, element.children(), element.text());
  }

  /**
   * Replaces any {@link Mark#ROWS} elements in {@code shown} with their rows from {@code later}.
   */
  private static Element unfold(Element later, Element shown) {
    if (!hasFold(shown)) {
      return shown;
    }
    var children = new ArrayList<Element>();
    Iterator<Element> original = later.children().iterator();
    for (var child : shown.children()) {
      if (child.attribute(MarkAttribute.EARLIER) != null
          || child.attribute(MarkAttribute.NOTES) != null) {
        children.add(child);
        continue;
      }
      if (child.name() == Mark.ROWS) {
        int count = Integer.parseInt(Objects.requireNonNull(child.attribute(MarkAttribute.ROWS)));
        for (int i = 0; i < count; i++) {
          var row = original.next();
          children.add(row);
        }
        continue;
      }
      children.add(unfold(original.next(), child));
    }
    return Differ.copy(shown, children);
  }

  private static boolean sameList(Element container, @Nullable Element list) {
    return list != null
        && container.name().equals(list.name())
        && container.attributes().equals(list.attributes());
  }

  private static boolean hasFold(Element element) {
    if (element.name() == Mark.ROWS) {
      return true;
    }
    for (var child : element.children()) {
      if (hasFold(child)) {
        return true;
      }
    }
    return false;
  }
}
