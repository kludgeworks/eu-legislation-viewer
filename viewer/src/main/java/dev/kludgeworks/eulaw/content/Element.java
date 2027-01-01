// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

import static dev.kludgeworks.eulaw.content.AttributeName.E_ID;
import static dev.kludgeworks.eulaw.content.ElementName.DELETED;
import static dev.kludgeworks.eulaw.content.ElementName.HEADING;
import static dev.kludgeworks.eulaw.content.ElementName.NUM;
import static dev.kludgeworks.eulaw.content.ElementName.OCCURRENCE;
import static dev.kludgeworks.eulaw.content.ElementName.SUBHEADING;
import static dev.kludgeworks.eulaw.content.ElementName.TAG;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
    Name name, Map<AttributeKey, Written> attributes, List<Element> children, String text) {

  /** The elements that say which provision an occurrence is: its label and its titles. */
  public static final Set<ElementName> TITLES = Set.of(NUM, HEADING, SUBHEADING);

  /** What an occurrence or a file of an annex holds before its content: its tag and its titles. */
  public static final Set<ElementName> OPENING = Set.of(TAG, NUM, HEADING, SUBHEADING);

  public Element {
    attributes = Map.copyOf(attributes);
    children = List.copyOf(children);
    if (!children.isEmpty() && !text.isEmpty()) {
      throw new IllegalArgumentException("Text beside elements in " + name);
    }
  }

  /**
   * Reads an element that Jackson wrote, for example in a kept comparison. The attributes of MathML
   * have no prefix, so only the name of the element tells them from the others.
   */
  @JsonCreator
  static Element read(
      @JsonProperty("name") String name,
      @JsonProperty("attributes") Map<String, String> attributes,
      @JsonProperty("children") List<Element> children,
      @JsonProperty("text") String text) {
    var of = Name.of(name);
    var keys = new HashMap<AttributeKey, Written>();
    attributes.forEach((key, value) -> keys.put(AttributeKey.of(of, key), new Written(value)));
    return new Element(of, keys, children, text);
  }

  /**
   * Returns its attribute {@code name}. Returns null if it has none, so that a view leaves out the
   * HTML attribute.
   */
  public @Nullable String attribute(TextKey name) {
    var written = attributes.get(name);
    return written == null ? null : written.value();
  }

  /** Returns the value of its attribute {@code name}, or null if it has none. */
  public <T extends Enum<T> & Coded> @Nullable T attribute(Choice<T> name) {
    var written = attributes.get(name.name());
    return written == null ? null : name.of().apply(written.value());
  }

  /** Returns whether its attribute {@code name} is true. */
  public boolean is(FlagName name) {
    var written = attributes.get(name);
    return written != null && Boolean.parseBoolean(written.value());
  }

  /** Returns any attribute as the text writes it, for code that writes it to a page. */
  public @Nullable Written written(AttributeKey name) {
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
      if (child.name() == DELETED) {
        continue;
      }
      var eId = child.name() == OCCURRENCE ? child.attribute(E_ID) : null;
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
      if (eId.equals(child.attribute(E_ID)) || contains(child, eId)) {
        return true;
      }
    }
    return false;
  }

  /** A constant of the spike on the cache of a pull request. */
  public static final int SPIKE = 1;
}
