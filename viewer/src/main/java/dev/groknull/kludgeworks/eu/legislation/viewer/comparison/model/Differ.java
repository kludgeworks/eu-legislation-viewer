// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison.Side;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Context;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Finds how one text differs from another, as the Differences view shows it. It works in four
 * stages:
 *
 * <ol>
 *   <li>{@link Occurrences} reads the occurrences of each text.
 *   <li>{@link Pairing} pairs the occurrences of the two texts: siblings with siblings, and an
 *       occurrence that moved into the occurrence before it, or out of it.
 *   <li>{@link Comparer} compares the occurrences, from the outermost occurrences inwards. An
 *       occurrence in only one text is inserted or deleted, with its occurrences. An occurrence in
 *       both texts whose own wording differs is changed ({@link OccurrenceEdits}), and the
 *       occurrences in it are compared in turn. Each is a {@link ComparedOccurrence}.
 *   <li>{@link Ordering} puts the differences in the order of the later text, each with what the
 *       later text has before it. {@link ShownOccurrence} gives an occurrence as its difference
 *       shows it.
 * </ol>
 *
 * <p>The occurrences of the two texts are in one order: the occurrences of the later text in their
 * order, and each deleted occurrence after the occurrence that it stood after.
 *
 * <p>The footnotes that an occurrence refers to are compared as part of it. A footnote that only
 * one text has, and each reference to it, says so ({@link Edits#ONLY}).
 *
 * <p>The own blocks of a changed occurrence are matched by what they say ({@link Pieces}). {@link
 * Edits} shows the edits of a changed block word by word.
 *
 * <p>These rules decide what counts as one difference:
 *
 * <ul>
 *   <li>A changed occurrence and the occurrences in it that differ are one difference if the same
 *       acts made all of them.
 *   <li>If the num of an occurrence only gained or lost its full stop, no act changed it. Thus the
 *       occurrence does not differ. For example, "11.3" to "11.3.".
 * </ul>
 */
@Service
public final class Differ {
  private final EditsOfAnOccurrence rules;
  private final Edits edits;
  private final TagsOfAnOccurrence tags;
  private final PairsOfTwoTexts pairs;
  private final Wording wording;

  /**
   * Makes the comparer of texts.
   *
   * @param rules the rules about what a difference is and how it shows
   * @param edits the editor of texts
   * @param tags the rules of the tags of an occurrence
   * @param pairs the rules that pair the occurrences of two texts
   * @param wording the reader of blocks
   */
  Differ(
      EditsOfAnOccurrence rules,
      Edits edits,
      TagsOfAnOccurrence tags,
      PairsOfTwoTexts pairs,
      Wording wording) {
    this.rules = rules;
    this.edits = edits;
    this.tags = tags;
    this.pairs = pairs;
    this.wording = wording;
  }

  /**
   * The differences of a later text from an earlier one, and what the later text has after the last
   * difference.
   *
   * @param differences the differences, in the order of the later text, each with what comes before
   *     it
   * @param closing what the later text has after the last difference. All of the later text if
   *     there are no differences.
   * @param withoutPreamble the text without a preamble, if the other text has one. The preamble is
   *     then not compared. Null if both texts have one, or if neither has one.
   */
  @ValueObject
  public record Compared(
      List<Difference> differences, List<Context> closing, @Nullable Side withoutPreamble) {
    public Compared {
      differences = List.copyOf(differences);
      closing = List.copyOf(closing);
    }
  }

  /**
   * Returns the differences of {@code to} from {@code from}, in the order of {@code to}. Each
   * deleted occurrence is where it stood, before the occurrences inserted in its place. If only one
   * text has a preamble, the preamble is not compared: the rule preamble-of-one-text.
   *
   * @param from the earlier text
   * @param fromTags the tags of the earlier text
   * @param to the later text
   * @param toTags the tags of the later text
   */
  public Compared differences(Element from, Tagging fromTags, Element to, Tagging toTags) {
    @Nullable Side withoutPreamble =
        rules.withoutPreamble(preamble(from), preamble(to)).orElse(null);
    var before =
        Occurrences.of(withoutPreamble == Side.LATER ? withoutPreamble(from) : from, fromTags);
    var after = Occurrences.of(withoutPreamble == Side.EARLIER ? withoutPreamble(to) : to, toTags);
    var comparer =
        new Comparer(rules, edits, tags, wording, before, after, pairs.pairing(before, after));
    var show = Ordering.of(rules, edits, wording, comparer.occurrences(null, null));
    return new Compared(show.placed(), show.closing(), withoutPreamble);
  }

  /**
   * Returns whether {@code text} has a preamble with occurrences in it. The occurrences are its
   * citations and its recitals. Legal-text has the preamble only in the text itself, between its
   * preface and its body, so the search stops there.
   */
  private static boolean preamble(Element text) {
    if (text.name().equals("preamble")) {
      return Occurrences.holdsOccurrences(text);
    }
    for (var child : text.children()) {
      if (child.name().equals("preamble") && Occurrences.holdsOccurrences(child)) {
        return true;
      }
    }
    return false;
  }

  /** Returns {@code element} without its preamble. */
  private static Element withoutPreamble(Element element) {
    var children = new ArrayList<Element>();
    for (var child : element.children()) {
      if (!child.name().equals("preamble")) {
        children.add(withoutPreamble(child));
      }
    }
    return copy(element, children);
  }

  static Element copy(Element element, List<Element> children) {
    return new Element(element.name(), element.attributes(), children, element.text());
  }

  /**
   * Returns {@code footnotes} as the footnotes of an occurrence, under its blocks and occurrences.
   */
  static Element footnotes(List<Element> footnotes) {
    return new Element("footnotes", Map.of(ShownOccurrence.NOTES, "true"), footnotes, "");
  }
}
