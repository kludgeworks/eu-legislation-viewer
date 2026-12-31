// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.content.AttributeNames.E_ID;
import static dev.kludgeworks.eulaw.content.AttributeNames.HREF;
import static dev.kludgeworks.eulaw.content.AttributeNames.RANK;
import static dev.kludgeworks.eulaw.content.ElementNames.CHANGED;
import static dev.kludgeworks.eulaw.content.ElementNames.DATE;
import static dev.kludgeworks.eulaw.content.ElementNames.DELETED;
import static dev.kludgeworks.eulaw.content.ElementNames.DOC_DATE;
import static dev.kludgeworks.eulaw.content.ElementNames.DOC_NUMBER;
import static dev.kludgeworks.eulaw.content.ElementNames.DOC_PURPOSE;
import static dev.kludgeworks.eulaw.content.ElementNames.DOC_TYPE;
import static dev.kludgeworks.eulaw.content.ElementNames.EMPHASIS;
import static dev.kludgeworks.eulaw.content.ElementNames.EOL;
import static dev.kludgeworks.eulaw.content.ElementNames.FOOTNOTE;
import static dev.kludgeworks.eulaw.content.ElementNames.FOOTNOTES;
import static dev.kludgeworks.eulaw.content.ElementNames.FOOTNOTE_REF;
import static dev.kludgeworks.eulaw.content.ElementNames.IMG;
import static dev.kludgeworks.eulaw.content.ElementNames.LIST;
import static dev.kludgeworks.eulaw.content.ElementNames.MATH;
import static dev.kludgeworks.eulaw.content.ElementNames.NUM;
import static dev.kludgeworks.eulaw.content.ElementNames.NUMBER;
import static dev.kludgeworks.eulaw.content.ElementNames.OCCURRENCE;
import static dev.kludgeworks.eulaw.content.ElementNames.P;
import static dev.kludgeworks.eulaw.content.ElementNames.QUOTE;
import static dev.kludgeworks.eulaw.content.ElementNames.REF;
import static dev.kludgeworks.eulaw.content.ElementNames.SPAN;
import static dev.kludgeworks.eulaw.content.ElementNames.T;
import static dev.kludgeworks.eulaw.content.ElementNames.TABLE;
import static dev.kludgeworks.eulaw.content.ElementNames.TAG;

import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.OccurrenceAround;
import dev.kludgeworks.eulaw.content.Tagging;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.SequencedMap;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The occurrences of a text that have an eId, in document order.
 *
 * <p>Each occurrence holds the occurrence that it is in, the occurrences in it and its own blocks.
 * Its own blocks are its num, its heading and the blocks that are not in an occurrence of their
 * own. This is true even inside a list of its points. An occurrence without an eId is part of the
 * occurrence that it is in. If two occurrences have the same eId, the first counts. A table is one
 * block of the occurrence that it is in, with the occurrences in its cells.
 *
 * <p>What a consolidation keeps of a deletion is not part of the text: the legal-text {@code
 * deleted}, a kept deletion. An occurrence in it is not one of the occurrences, and its words are
 * not in the blocks of an occurrence.
 *
 * <p>An occurrence holds the footnotes that its own blocks refer to. A footnote is matched through
 * the reference to it, not by its eId. The eId of a footnote is its place, note_N, and it changes
 * when a footnote before it comes or goes. The footnotes of a table are in the table, and those of
 * a file of an act as published are in its occurrence. They are compared where they are, as blocks.
 *
 * @param byEId the occurrences, by eId, in document order
 * @param outermost the eIds of the occurrences that are in no other occurrence, in order
 * @param tags the tags of the text, as the content module reads them. The tags of the act that
 *     deleted an occurrence are those of the deleted occurrence, not of the occurrence around it.
 * @param footnotes the footnotes of the text, at its end, by eId
 */
@ValueObject
public record Occurrences(
    SequencedMap<String, Occurrence> byEId,
    List<String> outermost,
    Tagging tags,
    Map<String, Element> footnotes) {

  public Occurrences {
    byEId = Collections.unmodifiableSequencedMap(new LinkedHashMap<>(byEId));
    outermost = List.copyOf(outermost);
    footnotes = Map.copyOf(footnotes);
  }

  @Override
  public SequencedMap<String, Occurrence> byEId() {
    return Collections.unmodifiableSequencedMap(byEId);
  }

  /**
   * The elements of legal-text that hold only running text or MathML: a paragraph, a num, a formula
   * and the inline elements. Legal-text has no footnotes in them.
   */
  private static final Set<String> RUNNING =
      Set.of(
          P,
          NUM,
          MATH,
          T,
          EMPHASIS,
          DATE,
          NUMBER,
          QUOTE,
          FOOTNOTE_REF,
          REF,
          EOL,
          SPAN,
          IMG,
          CHANGED,
          DOC_TYPE,
          DOC_NUMBER,
          DOC_DATE,
          DOC_PURPOSE);

  /**
   * Returns the occurrences of {@code text}.
   *
   * @param text the element of a text, {@code legalText}
   * @param tags the tags of that element, as the content module reads them
   */
  public static Occurrences of(Element text, Tagging tags) {
    var occurrences = new LinkedHashMap<String, Occurrence>();
    var outermost = new ArrayList<String>();
    var footnotes = footnotes(text);
    collect(text, null, null, outermost, occurrences, new ArrayDeque<>(), footnotes);
    return new Occurrences(occurrences, outermost, tags, footnotes);
  }

  /**
   * Returns the footnotes of the text that {@code element} refers to, at any depth, in the order of
   * their first reference.
   */
  public List<Element> footnotesOf(Element element) {
    var found = new LinkedHashMap<String, Element>();
    referred(element, footnotes, found);
    return List.copyOf(found.values());
  }

  /**
   * Returns the footnotes of {@code text}, by eId. A consolidation has them at its end. An act as
   * the Official Journal published it may have them at the end of an annex instead.
   */
  private static Map<String, Element> footnotes(Element text) {
    var footnotes = new HashMap<String, Element>();
    collectFootnotes(text, footnotes);
    return footnotes;
  }

  /**
   * Adds the footnotes of each {@code footnotes} in {@code element} to {@code footnotes}. A text
   * has them at its end, at the end of an occurrence or a file of an annex, and under a table,
   * wherever the table is. The search does not go into what holds only running text or MathML,
   * which cannot have them.
   */
  private static void collectFootnotes(Element element, Map<String, Element> footnotes) {
    for (var child : element.children()) {
      if (RUNNING.contains(child.name())) {
        continue;
      }
      if (!FOOTNOTES.equals(child.name())) {
        collectFootnotes(child, footnotes);
        continue;
      }
      for (var footnote : child.children()) {
        var eId = footnote.attribute(E_ID);
        if (eId != null && FOOTNOTE.equals(footnote.name())) {
          footnotes.put(eId, footnote);
        }
      }
    }
  }

  /**
   * Adds the footnotes of {@code footnotes} that {@code element} refers to, to {@code found}, by
   * eId. What a consolidation keeps of a deletion is not part of the text, nor are its footnotes.
   */
  private static void referred(
      Element element, Map<String, Element> footnotes, Map<String, Element> found) {
    if (FOOTNOTE_REF.equals(element.name())) {
      var href = element.attribute(HREF);
      var footnote =
          href == null || !href.startsWith("#") ? null : footnotes.get(href.substring(1));
      if (footnote != null) {
        found.putIfAbsent(href, footnote);
      }
      return;
    }
    if (DELETED.equals(element.name())) {
      return;
    }
    for (var child : element.children()) {
      referred(child, footnotes, found);
    }
  }

  /** Returns the occurrence {@code eId}. Returns null if there is no such occurrence. */
  public @Nullable Occurrence get(String eId) {
    return byEId.get(eId);
  }

  /**
   * Returns the occurrence of this text around the occurrence {@code eId}, whose element is in the
   * occurrence {@code parent} of this text ({@link OccurrenceAround}). For a level of an annex that
   * legal-text keeps flat, it is the level that holds it, not {@code parent}. Returns null if no
   * occurrence of this text holds it.
   */
  public @Nullable Occurrence around(String eId, @Nullable String parent) {
    var around = OccurrenceAround.of(eId, parent, byEId::containsKey);
    return around == null ? null : get(around);
  }

  /**
   * Returns the eIds of the occurrences directly in the occurrence {@code parent}. If {@code
   * parent} is null, returns the eIds of the outermost occurrences.
   */
  public List<String> in(@Nullable String parent) {
    if (parent == null) {
      return outermost;
    }
    var occurrence = get(parent);
    return occurrence == null ? List.of() : occurrence.occurrences();
  }

  private static void collect(
      Element element,
      @Nullable String parent,
      @Nullable Element container,
      List<String> siblings,
      Map<String, Occurrence> occurrences,
      Deque<Ranked> ranked,
      Map<String, Element> footnotes) {
    if (DELETED.equals(element.name()) || FOOTNOTES.equals(element.name()) || block(element)) {
      return;
    }
    var eId = eId(element);
    if (eId != null && !occurrences.containsKey(eId)) {
      var blocks = new ArrayList<Element>();
      own(element, blocks);
      var section = section(eId, element, parent, occurrences, ranked);
      var list = list(container);
      var referred = new LinkedHashMap<String, Element>();
      blocks.forEach(block -> referred(block, footnotes, referred));
      var ownFootnotes = List.copyOf(referred.values());
      // Put the occurrence now, so that it comes before the occurrences in it in document order.
      // Put it again
      // in the same place when the occurrences in it are known.
      occurrences.put(
          eId,
          new Occurrence(eId, parent, section, element, blocks, ownFootnotes, List.of(), list));
      siblings.add(eId);
      var inside = new ArrayList<String>();
      for (var child : element.children()) {
        collect(child, eId, element, inside, occurrences, ranked, footnotes);
      }
      occurrences.put(
          eId, new Occurrence(eId, parent, section, element, blocks, ownFootnotes, inside, list));
      return;
    }
    for (var child : element.children()) {
      collect(child, parent, element, siblings, occurrences, ranked, footnotes);
    }
  }

  /**
   * Returns the section of the occurrence {@code eId}. If the occurrence has a rank, the section is
   * the occurrence itself. It goes under the last open occurrence ranked above it, as {@code
   * Outlines} nests them. If the occurrence has no rank, the section is the last open ranked
   * occurrence whose parent also encloses this occurrence.
   */
  private static @Nullable String section(
      String eId,
      Element element,
      @Nullable String parent,
      Map<String, Occurrence> occurrences,
      Deque<Ranked> ranked) {
    var rank = element.attribute(RANK);
    if (rank != null) {
      var value = Integer.parseInt(rank);
      while (!ranked.isEmpty() && ranked.peekFirst().rank() >= value) {
        ranked.removeFirst();
      }
      ranked.addFirst(new Ranked(eId, value, parent));
      return eId;
    }
    var enclosing = new HashSet<String>();
    for (var at = parent; at != null; at = Objects.requireNonNull(occurrences.get(at)).parent()) {
      enclosing.add(at);
    }
    for (var open : ranked) {
      if (open.parent() == null || enclosing.contains(open.parent())) {
        return open.eId();
      }
    }
    return null;
  }

  /** Returns {@code container} without its items, if it is a list. Returns null if it is not. */
  private static @Nullable Element list(@Nullable Element container) {
    return container == null || !LIST.equals(container.name())
        ? null
        : new Element(container.name(), container.attributes(), List.of(), container.text());
  }

  /** An occurrence with a rank that is still open for the occurrences after it. */
  @ValueObject
  private record Ranked(String eId, int rank, @Nullable String parent) {}

  /**
   * Adds the blocks of {@code element} that are not in an occurrence of their own to {@code
   * blocks}. The footnotes at the end of an annex are not its blocks: each belongs to the
   * occurrence that refers to it.
   */
  private static void own(Element element, List<Element> blocks) {
    for (var child : element.children()) {
      if (eId(child) != null
          || TAG.equals(child.name())
          || DELETED.equals(child.name())
          || FOOTNOTES.equals(child.name())) {
        continue;
      }
      if (holdsOccurrences(child)) {
        own(child, blocks);
      } else {
        blocks.add(child);
      }
    }
  }

  /**
   * Returns how many own blocks of {@code element} come before the occurrence {@code eId} in it, as
   * {@link #own} reads them. Empty if it has no such occurrence.
   */
  static OptionalInt blocksBefore(Element element, String eId) {
    var count = new AtomicInteger();
    return before(element, eId, count) ? OptionalInt.of(count.get()) : OptionalInt.empty();
  }

  private static boolean before(Element element, String eId, AtomicInteger count) {
    for (var child : element.children()) {
      var id = eId(child);
      if (eId.equals(id)) {
        return true;
      }
      if (id != null
          || TAG.equals(child.name())
          || DELETED.equals(child.name())
          || FOOTNOTES.equals(child.name())) {
        continue;
      }
      if (holdsOccurrences(child)) {
        if (before(child, eId, count)) {
          return true;
        }
      } else {
        count.incrementAndGet();
      }
    }
    return false;
  }

  /**
   * Returns whether {@code element} has an occurrence of the text in it, at any depth. An
   * occurrence of a kept deletion does not count.
   */
  static boolean holdsOccurrences(Element element) {
    return !block(element)
        && element.children().stream()
            .filter(child -> !DELETED.equals(child.name()))
            .anyMatch(child -> eId(child) != null || holdsOccurrences(child));
  }

  /**
   * Returns whether {@code element} is one block, with the occurrences in it. A table is one block.
   * The converter numbers the lists in its cells through the document, so one list inserted in a
   * cell renumbers the occurrences of every list after it. For example,
   * tab_1/tr_14/td_2/list_2/idt_1 becomes list_3/idt_1. {@link Edits} compares a table by its rows
   * and cells instead.
   */
  static boolean block(Element element) {
    return TABLE.equals(element.name());
  }

  /**
   * Returns the eId of an occurrence. Returns null for any other element, for example a footnote.
   */
  static @Nullable String eId(Element element) {
    return OCCURRENCE.equals(element.name()) ? element.attribute(E_ID) : null;
  }

  /**
   * An occurrence.
   *
   * @param eId its eId
   * @param parent the eId of the occurrence that it is in. Null for an outermost occurrence.
   * @param section the eId of the occurrence with a rank that it is in, as an outline nests them.
   *     It is the occurrence itself if the occurrence has a rank. Null if it is in no such
   *     occurrence.
   * @param element the occurrence as the text has it, with the occurrences in it
   * @param blocks its own blocks, in order
   * @param footnotes the footnotes of the text that its own blocks refer to, in the order of their
   *     first reference
   * @param occurrences the eIds of the occurrences directly in it, in order
   * @param list the list that it is an item of, without its items. The list keeps its kind, for
   *     example alpha or dash. Null if it is in no list.
   */
  @ValueObject
  public record Occurrence(
      String eId,
      @Nullable String parent,
      @Nullable String section,
      Element element,
      List<Element> blocks,
      List<Element> footnotes,
      List<String> occurrences,
      @Nullable Element list) {
    public Occurrence {
      blocks = List.copyOf(blocks);
      footnotes = List.copyOf(footnotes);
      occurrences = List.copyOf(occurrences);
    }
  }
}
