// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content.model;

import static dev.kludgeworks.eulaw.content.AttributeName.E_ID;
import static dev.kludgeworks.eulaw.content.AttributeName.RANK;
import static dev.kludgeworks.eulaw.content.ElementName.DELETED;
import static dev.kludgeworks.eulaw.content.ElementName.FOOTNOTE;
import static dev.kludgeworks.eulaw.content.ElementName.HEADING;
import static dev.kludgeworks.eulaw.content.ElementName.LONG_TITLE;
import static dev.kludgeworks.eulaw.content.ElementName.NUM;
import static dev.kludgeworks.eulaw.content.ElementName.OCCURRENCE;
import static dev.kludgeworks.eulaw.content.ElementName.P;
import static dev.kludgeworks.eulaw.content.ElementName.TR;

import dev.kludgeworks.eulaw.content.AttributeValues.OccurrenceKind;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.ElementName;
import dev.kludgeworks.eulaw.content.Outline;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Makes the outline of a text, when the text is stored.
 *
 * <p>The outline holds the occurrences that have a rank, in the order in which a reader meets them.
 * Each occurrence is under the last occurrence of a higher rank before it. It does not hold an
 * occurrence in a kept deletion: a kept deletion is not in force, and the page shows only the mark
 * of the deletion there. The labels and headings are the plain text of the running text ({@link
 * RunningText#text(List)}), as the page prints them: with their quotation marks and formulas,
 * without the footnotes that they cite and without the words that an amendment deleted.
 *
 * <p>The outline also holds the eIds of elements outside blocks, including empty occurrences. These
 * include the occurrences in kept deletions, so that a place that Cellar names at a deleted
 * provision finds it. The live set holds the eIds of elements that are not a kept deletion and are
 * not in one.
 *
 * <p>{@link OutlinesVersion} is the version of these rules, of the form of the {@link Outline} that
 * the store keeps, of the rules of {@link RunningText} and of the rules of {@code Tagging}, which
 * reads the tags that the store keeps with the outline. A kept outline that other rules made is
 * made again.
 */
public final class Outlines {

  /**
   * The blocks: what a reader reads and what an amendment replaces. They are not containers, and
   * the outline does not look into them.
   */
  private static final Set<ElementName> NOT_WALKED =
      Set.of(P, HEADING, TR, FOOTNOTE, LONG_TITLE, NUM);

  private final List<Occurrence> outermost = new ArrayList<>();
  private final List<String> eIds = new ArrayList<>();
  private final Set<String> live = new HashSet<>();
  private final Deque<Occurrence> open = new ArrayDeque<>();

  private Outlines() {}

  /**
   * Returns the outline of a text.
   *
   * @param text the element of a text, {@code legalText}
   */
  public static Outline of(Element text) {
    var outlines = new Outlines();
    outlines.walk(text, false);
    return new Outline(
        outlines.outermost.stream().map(Occurrence::entry).toList(), outlines.eIds, outlines.live);
  }

  /**
   * Walks a container and the containers in it, in order. {@code deleted} is true at a kept
   * deletion and in it. The walk adds these eIds only to the list of all eIds.
   */
  private void walk(Element container, boolean deleted) {
    var eId = container.attribute(E_ID);
    if (eId != null) {
      eIds.add(eId);
      if (!deleted) {
        live.add(eId);
      }
    }
    var rank = container.attribute(RANK);
    if (!deleted && rank != null && container.name() == OCCURRENCE) {
      add(container, Integer.parseInt(rank));
    }
    for (var child : container.children()) {
      if (!NOT_WALKED.contains(child.name())) {
        walk(child, deleted || child.name() == DELETED);
      }
    }
  }

  /** Adds an occurrence with a title, under the last open occurrence that is ranked above it. */
  private void add(Element element, int rank) {
    var occurrence =
        new Occurrence(
            Objects.requireNonNullElse(element.attribute(E_ID), ""),
            element.attribute(OccurrenceKind.KIND_KEY),
            title(element, NUM),
            title(element, HEADING),
            rank);
    while (!open.isEmpty() && open.peekFirst().rank >= rank) {
      open.removeFirst();
    }
    (open.isEmpty() ? outermost : open.peekFirst().under).add(occurrence);
    open.addFirst(occurrence);
  }

  /**
   * Returns the plain text of the child {@code name} of the occurrence, for example its num or its
   * heading, on one line. Returns an empty string if the occurrence has no such child.
   */
  private static String title(Element occurrence, ElementName name) {
    return LegalText.child(occurrence, name)
        .map(child -> RunningText.text(child.children()).replaceAll("\\s+", " ").strip())
        .orElse("");
  }

  /**
   * An occurrence in the outline while it is read. The occurrences under it are still being added.
   */
  private static final class Occurrence {
    final String eId;
    final @Nullable OccurrenceKind kind;
    final String num;
    final String heading;
    final int rank;
    final List<Occurrence> under = new ArrayList<>();

    Occurrence(String eId, @Nullable OccurrenceKind kind, String num, String heading, int rank) {
      this.eId = eId;
      this.kind = kind;
      this.num = num;
      this.heading = heading;
      this.rank = rank;
    }

    Outline.Entry entry() {
      return new Outline.Entry(
          eId, kind, num, heading, under.stream().map(Occurrence::entry).toList());
    }
  }
}
