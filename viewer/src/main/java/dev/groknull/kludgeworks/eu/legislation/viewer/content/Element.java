// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * An element of a legal text, as it was stored. Its eIds and footnote references are as the
 * converter wrote them. Legal-text never mixes text with elements, so an element holds one or the
 * other.
 *
 * @param name its name, as the legal-text JSON has it. The name is local, for example {@code p} or
 *     {@code occurrence}, or prefixed, for example {@code m:math}.
 * @param attributes its attributes, by the same names. For example, {@code eId} or {@code
 *     xml:lang}.
 * @param children its child elements, in order. None for an element of text.
 * @param text its text. Only the MathML tokens, for example {@code mi} and {@code mo}, hold text.
 *     Legal-text keeps its own text in attributes, for example the {@code v} of {@code t} or of
 *     {@code number}. Empty for any other element.
 */
@ValueObject
public record Element(
    String name, Map<String, String> attributes, List<Element> children, String text) {

  /** A table. */
  public static final String TABLE = "table";

  /** A row of a table. */
  public static final String TABLE_ROW = "tr";

  /** A group of rows of a table. */
  public static final String ROW_GROUP = "rowGroup";

  /** The act and the modification that put an occurrence in its form. */
  public static final String TAG = "tag";

  /** The number of an occurrence or a block, for example {@code (a)}. */
  public static final String NUMBER = "num";

  /** A run of text. */
  public static final String TEXT_RUN = "t";

  /** A footnote. */
  public static final String FOOTNOTE = "footnote";

  /** The footnotes of a part of the text. */
  public static final String FOOTNOTES = "footnotes";

  /** The place in the text that refers to a footnote. */
  public static final String FOOTNOTE_REFERENCE = "footnoteRef";

  /** A consolidation's kept deletions, which are not part of the text. */
  public static final String KEPT_DELETIONS = "deleted";

  /** A figure. */
  public static final String FIGURE = "figure";

  /** Quoted text. */
  public static final String QUOTATION = "quote";

  /** An image. */
  public static final String IMAGE = "img";

  /** A MathML formula, by its local name. */
  public static final String MATH = "math";

  /** A MathML formula, by its prefixed name. */
  public static final String PREFIXED_MATH = "m:math";

  /** The signatures at the end of an act. */
  public static final String SIGNATURE = "signature";

  /** The line of a signature that says where and when the act was done. */
  public static final String PLACE_AND_DATE = "placeAndDate";

  /** The preamble of an act. */
  public static final String PREAMBLE = "preamble";

  /** A provision or other addressable part of a text, with an eId. */
  public static final String OCCURRENCE = "occurrence";

  public Element {
    attributes = Map.copyOf(attributes);
    children = List.copyOf(children);
    if (!children.isEmpty() && !text.isEmpty()) {
      throw new IllegalArgumentException("Text beside elements in " + name);
    }
  }

  /**
   * Returns its attribute {@code name}. Returns null if it has none, so that a view leaves out the
   * HTML attribute.
   */
  public @Nullable String attribute(String name) {
    return attributes.get(name);
  }

  /**
   * Returns its occurrences from the occurrence {@code first} to the occurrence {@code last}, in
   * order, as a fold of a comparison holds them.
   *
   * <ul>
   *   <li>Each occurrence is whole, with the occurrences in it. The occurrences in it do not appear
   *       again on their own.
   *   <li>They may start inside an occurrence and end outside it.
   *   <li>They leave out the occurrences of a consolidation's kept deletions, in {@code deleted}.
   * </ul>
   *
   * <p>Returns none if it does not have {@code first}.
   */
  public List<Element> occurrences(String first, String last) {
    var found = new ArrayList<Element>();
    collect(this, first, last, Position.BEFORE, found);
    return found;
  }

  /** Where a walk is: before {@code first}, between {@code first} and {@code last}, or after. */
  private enum Position {
    BEFORE,
    IN,
    AFTER
  }

  /**
   * Adds the occurrences of {@code element} that are between {@code first} and {@code last} to
   * {@code found}, from position {@code at}. Returns the position after {@code element}.
   */
  private static Position collect(
      Element element, String first, String last, Position at, List<Element> found) {
    var now = at;
    for (var child : element.children()) {
      if (now == Position.AFTER) {
        return now;
      }
      // A consolidation keeps its kept deletions here. They are not part of the text.
      if (KEPT_DELETIONS.equals(child.name())) {
        continue;
      }
      var eId = OCCURRENCE.equals(child.name()) ? child.attribute("eId") : null;
      if (eId != null && eId.equals(first)) {
        now = Position.IN;
      }
      if (eId != null && now == Position.IN) {
        found.add(child);
        if (eId.equals(last) || contains(child, last)) {
          now = Position.AFTER;
        }
      } else {
        now = collect(child, first, last, now, found);
      }
    }
    return now;
  }

  private static boolean contains(Element element, String eId) {
    for (var child : element.children()) {
      if (eId.equals(child.attribute("eId")) || contains(child, eId)) {
        return true;
      }
    }
    return false;
  }
}
