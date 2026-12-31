// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.content.ElementName.DELETED;
import static dev.kludgeworks.eulaw.content.ElementName.FOOTNOTES;
import static dev.kludgeworks.eulaw.content.ElementName.LONG_TITLE;
import static dev.kludgeworks.eulaw.content.ElementName.NUM;
import static dev.kludgeworks.eulaw.content.ElementName.PREAMBLE;
import static dev.kludgeworks.eulaw.content.ElementName.PREFACE;

import dev.kludgeworks.eulaw.comparison.ActPage.Citation;
import dev.kludgeworks.eulaw.comparison.Comparison.Side;
import dev.kludgeworks.eulaw.comparison.Difference;
import dev.kludgeworks.eulaw.comparison.Difference.Context;
import dev.kludgeworks.eulaw.comparison.Replaced;
import dev.kludgeworks.eulaw.content.AttributeValues.OccurrenceKind;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.MarkAttribute;
import dev.kludgeworks.eulaw.content.Tagging;
import dev.kludgeworks.eulaw.content.Written;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
 * one text has, and each reference to it, says so ({@link dev.kludgeworks.eulaw.content.OnlyIn}).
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
  private final WordsOfAText words;

  /**
   * Makes the comparer of texts.
   *
   * @param rules the rules about what a difference is and how it shows
   * @param edits the editor of texts
   * @param tags the rules of the tags of an occurrence
   * @param pairs the rules that pair the occurrences of two texts
   * @param wording the reader of blocks
   * @param words the rules about numbers and words
   */
  Differ(
      EditsOfAnOccurrence rules,
      Edits edits,
      TagsOfAnOccurrence tags,
      PairsOfTwoTexts pairs,
      Wording wording,
      WordsOfAText words) {
    this.rules = rules;
    this.edits = edits;
    this.tags = tags;
    this.pairs = pairs;
    this.wording = wording;
    this.words = words;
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
   * @param replaced the replacements in Cellar, which can also pair two occurrences (the rule
   *     replaced-occurrence-pairs)
   */
  public Compared differences(
      Element from, Tagging fromTags, Element to, Tagging toTags, Set<Replaced> replaced) {
    var read = compared(from, fromTags, to, toTags, replaced);
    var comparer =
        new Comparer(rules, edits, tags, wording, read.before(), read.after(), read.pairing());
    var show = Ordering.of(rules, edits, wording, comparer.occurrences(null, null));
    return new Compared(show.placed(), show.closing(), read.withoutPreamble());
  }

  /**
   * Returns whether {@code text} has a preamble with occurrences in it. The occurrences are its
   * citations and its recitals. Legal-text has the preamble only in the text itself, between its
   * preface and its body, so the search stops there.
   */
  private static boolean preamble(Element text) {
    if (text.name() == PREAMBLE) {
      return Occurrences.holdsOccurrences(text);
    }
    for (var child : text.children()) {
      if (child.name() == PREAMBLE && Occurrences.holdsOccurrences(child)) {
        return true;
      }
    }
    return false;
  }

  /** Returns {@code element} without its preamble. */
  private static Element withoutPreamble(Element element) {
    var children = new ArrayList<Element>();
    for (var child : element.children()) {
      if (child.name() != PREAMBLE) {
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
    return new Element(FOOTNOTES, Map.of(MarkAttribute.NOTES, new Written("true")), footnotes, "");
  }

  /**
   * Returns how the text cites the occurrence {@code eId}. Empty if the text does not have it.
   *
   * @param deleted whether the occurrence is a kept deletion, which the comparison does not read
   */
  public Optional<Citation> citation(Element text, Tagging tags, String eId, boolean deleted) {
    if (deleted) {
      return keptDeletion(text, eId, false)
          .map(element -> {
            var kind = element.attribute(OccurrenceKind.KIND_KEY);
            var num =
                element.children().stream()
                    .filter(child -> child.name() == NUM)
                    .findFirst()
                    .map(wording::joined)
                    .orElse("");
            return citation(kind, num);
          });
    }
    return Optional.ofNullable(Occurrences.of(text, tags).get(eId))
        .map(occurrence -> Comparer.sibling(wording, occurrence))
        .map(sibling -> citation(sibling.kind(), sibling.num()));
  }

  /** Returns how a text cites an occurrence of {@code kind} whose num says {@code num}. */
  public Citation citation(@Nullable OccurrenceKind kind, String num) {
    return new Citation(kind, words.num(num.strip()));
  }

  /** Returns the occurrence {@code eId} in a kept deletion of {@code element}. */
  private static Optional<Element> keptDeletion(Element element, String eId, boolean inDeletion) {
    var deletion = inDeletion || element.name() == DELETED;
    if (deletion && eId.equals(Occurrences.eId(element))) {
      return Optional.of(element);
    }
    for (var child : element.children()) {
      var found = keptDeletion(child, eId, deletion);
      if (found.isPresent()) {
        return found;
      }
    }
    return Optional.empty();
  }

  /** An occurrence in the two stored texts, without the marks of a comparison. */
  @ValueObject
  public record BeforeAndAfter(@Nullable Element before, @Nullable Element after) {}

  /** Returns the title of the act in two texts. */
  public BeforeAndAfter titles(Element earlier, Element later) {
    return new BeforeAndAfter(longTitle(earlier), longTitle(later));
  }

  /**
   * Returns the occurrence {@code eId} of the later text, and the occurrence that it was. The pairs
   * are those of {@link #differences}, with the same {@code replaced}.
   */
  public BeforeAndAfter paired(
      Element earlier,
      Tagging earlierTags,
      Element later,
      Tagging laterTags,
      String eId,
      Set<Replaced> replaced) {
    var compared = compared(earlier, earlierTags, later, laterTags, replaced);
    var is = compared.after().get(eId);
    var was = is == null ? compared.before().get(eId) : compared.pairing().was(is);
    return new BeforeAndAfter(was == null ? null : was.element(), is == null ? null : is.element());
  }

  /**
   * Returns the eId that the occurrence {@code eId} of one text has in the other text, by the
   * pairing of the two texts. Empty if the other text does not have it. The pairs are those of
   * {@link #differences}, with the same {@code replaced}.
   *
   * @param inLater whether {@code eId} is an occurrence of the later text
   */
  public Optional<String> eIdInTheOther(
      Element earlier,
      Tagging earlierTags,
      Element later,
      Tagging laterTags,
      String eId,
      boolean inLater,
      Set<Replaced> replaced) {
    var compared = compared(earlier, earlierTags, later, laterTags, replaced);
    var from = inLater ? compared.after().get(eId) : compared.before().get(eId);
    var other =
        from == null
            ? (inLater ? compared.before() : compared.after()).get(eId)
            : inLater ? compared.pairing().was(from) : compared.pairing().is(from);
    return Optional.ofNullable(other).map(Occurrences.Occurrence::eId);
  }

  /** The occurrences of two texts, without a preamble that only one text has, and their pairs. */
  @ValueObject
  private record Read(
      Occurrences before, Occurrences after, Pairing pairing, @Nullable Side withoutPreamble) {}

  private Read compared(
      Element earlier,
      Tagging earlierTags,
      Element later,
      Tagging laterTags,
      Set<Replaced> replaced) {
    @Nullable Side withoutPreamble =
        rules.withoutPreamble(preamble(earlier), preamble(later)).orElse(null);
    var before =
        Occurrences.of(
            withoutPreamble == Side.LATER ? withoutPreamble(earlier) : earlier, earlierTags);
    var after =
        Occurrences.of(withoutPreamble == Side.EARLIER ? withoutPreamble(later) : later, laterTags);
    return new Read(before, after, pairs.pairing(before, after, replaced), withoutPreamble);
  }

  /**
   * Returns the wording of {@code difference} in the two texts. A deletion or an insertion has one
   * side. A change pairs as in {@link #differences}, with the same {@code replaced}.
   */
  public BeforeAndAfter wording(
      Element earlier,
      Tagging earlierTags,
      Element later,
      Tagging laterTags,
      Difference difference,
      Set<Replaced> replaced) {
    var eId = difference.eId();
    return switch (difference.kind()) {
      case DELETED -> {
        var was = Occurrences.of(earlier, earlierTags).get(eId);
        yield new BeforeAndAfter(was == null ? null : was.element(), null);
      }
      case INSERTED -> {
        var is = Occurrences.of(later, laterTags).get(eId);
        yield new BeforeAndAfter(null, is == null ? null : is.element());
      }
      case CHANGED -> {
        var pair = paired(earlier, earlierTags, later, laterTags, eId, replaced);
        yield pair.after() == null ? new BeforeAndAfter(null, null) : pair;
      }
    };
  }

  private static @Nullable Element longTitle(Element text) {
    return text.children().stream()
        .filter(child -> child.name() == PREFACE)
        .flatMap(preface -> preface.children().stream())
        .filter(child -> child.name() == LONG_TITLE)
        .findFirst()
        .orElse(null);
  }
}
