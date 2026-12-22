// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.rules.BusinessRule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.rules.RulePoint;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Occurrences.Occurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * The feature "How the occurrences of two texts pair": one function for each of its rules about
 * occurrences. The rules that pair siblings are the rule point {@link SiblingRule}. A rule reads
 * facts and gives one new fact: the pairs that it makes, or the occurrences that pair with a kept
 * deletion. It does not call another rule: {@link Pairing} applies the rules about occurrences in
 * order, and {@link Edits} the rule about tables. {@link Pieces} applies the rule about blocks.
 */
final class HowTwoTextsPair {
  private static final Set<String> TITLES = Set.of("num", "heading", "subheading");

  private HowTwoTextsPair() {}

  /**
   * Two occurrences that are one occurrence.
   *
   * @param was the occurrence of the earlier text
   * @param is the occurrence of the later text
   */
  record Pair(Occurrence was, Occurrence is) {}

  /**
   * The occurrences directly in two occurrences that pair, or the outermost occurrences of the two
   * texts.
   *
   * <p>The eId of an occurrence starts with the eId of the occurrence that it is in. If that
   * occurrence was renumbered or moved, the occurrences in it have other eIds in the two texts.
   * Thus siblings are matched by their eId without that start.
   *
   * @param earlier the occurrences of the earlier text, in order
   * @param later the occurrences of the later text, in order
   * @param earlierIn the eId of the occurrence that {@code earlier} are in. Null for the outermost
   *     occurrences.
   * @param laterIn the eId of the occurrence that {@code later} are in. Null for the outermost
   *     occurrences.
   */
  record Siblings(
      List<Occurrence> earlier,
      List<Occurrence> later,
      @Nullable String earlierIn,
      @Nullable String laterIn) {

    /** Returns the eId of each earlier occurrence, without the eId of the occurrence it is in. */
    private List<String> earlierIds() {
      return earlier.stream().map(occurrence -> relative(occurrence.eId(), earlierIn)).toList();
    }

    /** Returns the eId of each later occurrence, without the eId of the occurrence it is in. */
    private List<String> laterIds() {
      return later.stream().map(occurrence -> relative(occurrence.eId(), laterIn)).toList();
    }

    /** Returns, for each eId of the earlier occurrences, the position of the one that has it. */
    private Map<String, Integer> positions() {
      var ids = earlierIds();
      var position = new HashMap<String, Integer>();
      for (var i = 0; i < ids.size(); i++) {
        position.put(ids.get(i), i);
      }
      return position;
    }

    /**
     * Returns, for each later occurrence, whether an act renumbered it between the two texts. It
     * then has a tag of a renumbering that the earlier occurrence of the same eId does not have.
     */
    private boolean[] newlyRenumbered() {
      var position = positions();
      var ids = laterIds();
      var renumbered = new boolean[later.size()];
      for (var j = 0; j < later.size(); j++) {
        var same = position.get(ids.get(j));
        var tags = renumberings(later.get(j));
        renumbered[j] =
            !tags.isEmpty()
                && !tags.equals(same == null ? Set.of() : renumberings(earlier.get(same)));
      }
      return renumbered;
    }
  }

  /**
   * A later text can keep an occurrence that an act deleted, and have a live occurrence with the
   * same eId. The occurrence of the earlier text with that eId pairs with the kept deletion, not
   * with the live occurrence. A kept deletion is not an occurrence of the text, so the earlier
   * occurrence pairs with no occurrence of the later text, and the comparison shows it as deleted.
   * For example, the text of 2015/1998 of 1 January 2026 keeps point 6.1.3, deleted by 2019/103,
   * before the point 6.1.3 that 2022/1174 inserted.
   *
   * <p>This rule is not for an earlier text that keeps the deletion too. Its live occurrence with
   * that eId is the live occurrence of the later text.
   *
   * @param before the occurrences of the earlier text
   * @param after the occurrences of the later text
   * @return the eIds of the occurrences of the earlier text that pair with a kept deletion
   */
  @BusinessRule(group = RuleGroup.HOW_TWO_TEXTS_PAIR, name = "kept-deletion-pairs-first")
  static Set<String> keptDeletionPairsFirst(Occurrences before, Occurrences after) {
    var found = new HashSet<String>();
    for (var eId : after.tags().deletedOccurrences().keySet()) {
      if (after.get(eId) != null
          && before.get(eId) != null
          && !before.tags().deletedOccurrences().containsKey(eId)) {
        found.add(eId);
      }
    }
    return Set.copyOf(found);
  }

  /**
   * The rule point of how siblings pair: the occurrences in two occurrences that pair. Each rule is
   * a step of {@link #SIBLINGS}. It gets the pairs of the steps before it, and gives only the pairs
   * that it adds.
   */
  @RulePoint
  interface SiblingRule {

    /** Returns the pairs that this rule adds among {@code siblings} to the pairs {@code sofar}. */
    List<Pair> pair(Siblings siblings, List<Pair> sofar);
  }

  /**
   * The sibling rules, in the order that they apply. The order is important: an earlier sibling
   * that pairs with a renumbered occurrence does not also pair by its place.
   */
  static final List<SiblingRule> SIBLINGS =
      List.of(new RenumberedOccurrence(), new SiblingsPairByPlace());

  /**
   * Returns the pairs among {@code siblings} that the rules of {@link #SIBLINGS} make, in order.
   */
  static List<Pair> pairs(Siblings siblings) {
    var pairs = new ArrayList<Pair>();
    for (var rule : SIBLINGS) {
      pairs.addAll(rule.pair(siblings, List.copyOf(pairs)));
    }
    return pairs;
  }

  /**
   * An occurrence that an act newly renumbered pairs with the earlier occurrence that it was. That
   * occurrence has another eId, and says the same or is alike from {@link Likeness#MINIMUM},
   * without its num and its headings. Renumbering keeps the order of the occurrences, so these
   * pairs are in order, with the greatest likeness in all.
   */
  static final class RenumberedOccurrence implements SiblingRule {
    @Override
    @BusinessRule(group = RuleGroup.HOW_TWO_TEXTS_PAIR, name = "renumbered-occurrence")
    public List<Pair> pair(Siblings siblings, List<Pair> sofar) {
      var renumbered = siblings.newlyRenumbered();
      var candidates = new ArrayList<Integer>();
      for (var j = 0; j < renumbered.length; j++) {
        if (renumbered[j]) {
          candidates.add(j);
        }
      }
      if (candidates.isEmpty()) {
        return List.of();
      }
      var earlier = siblings.earlier();
      var later = siblings.later();
      var earlierIds = siblings.earlierIds();
      var laterIds = siblings.laterIds();
      var earlierSaid = earlier.stream().map(HowTwoTextsPair::substantive).toList();
      var earlierWords = earlierSaid.stream().map(Likeness::words).toList();
      var laterSaid = candidates.stream().map(j -> substantive(later.get(j))).toList();
      var laterWords = laterSaid.stream().map(Likeness::words).toList();
      var found =
          Likeness.best(
              earlier.size(),
              candidates.size(),
              (i, k) -> {
                if (earlierIds.get(i).equals(laterIds.get(candidates.get(k)))) {
                  return 0.0;
                }
                var said = laterSaid.get(k);
                return !said.isEmpty() && said.equals(earlierSaid.get(i))
                    ? 1.0
                    : Likeness.of(earlierWords.get(i), laterWords.get(k));
              });
      var pairs = new ArrayList<Pair>();
      for (var k = 0; k < found.length; k++) {
        if (found[k] >= 0) {
          pairs.add(new Pair(earlier.get(found[k]), later.get(candidates.get(k))));
        }
      }
      return pairs;
    }
  }

  /**
   * Among siblings, an occurrence pairs with the earlier sibling of the same eId: by its place in
   * the occurrence around it. This rule is not for an occurrence that an act newly renumbered, nor
   * for an earlier sibling that pairs already. {@link Pairing} also leaves out an earlier sibling
   * that pairs with a kept deletion ({@link #keptDeletionPairsFirst}).
   *
   * <ul>
   *   <li>The place of the occurrence around it does not count. Thus the occurrences in a
   *       renumbered occurrence, or in an occurrence that moved, still pair.
   *   <li>The words of the occurrence do not count. Thus an occurrence that an act replaced where
   *       it stands pairs with what it was.
   * </ul>
   */
  static final class SiblingsPairByPlace implements SiblingRule {
    @Override
    @BusinessRule(
        group = RuleGroup.HOW_TWO_TEXTS_PAIR,
        name = "siblings-pair-by-place",
        revision = 3)
    public List<Pair> pair(Siblings siblings, List<Pair> sofar) {
      var taken = new HashSet<String>();
      for (var pair : sofar) {
        taken.add(pair.was().eId());
      }
      var position = siblings.positions();
      var newlyRenumbered = siblings.newlyRenumbered();
      var laterIds = siblings.laterIds();
      var pairs = new ArrayList<Pair>();
      for (var j = 0; j < siblings.later().size(); j++) {
        var same = position.get(laterIds.get(j));
        if (!newlyRenumbered[j] && same != null) {
          var was = siblings.earlier().get(same);
          if (taken.add(was.eId())) {
            pairs.add(new Pair(was, siblings.later().get(j)));
          }
        }
      }
      return pairs;
    }
  }

  /**
   * An occurrence as the comparison reads it.
   *
   * @param occurrence the occurrence
   * @param num what its num says, as the comparison reads it. Empty if it has no num.
   * @param words how often each word occurs in its own blocks, without its num and its headings
   */
  record ReadOccurrence(Occurrence occurrence, String num, Map<String, Integer> words) {}

  /** The occurrences that can be one occurrence, moved. */
  sealed interface Moved {

    /**
     * Occurrences that one text has in an occurrence, and the other text has right after that
     * occurrence, as its siblings. None of them pairs yet.
     *
     * @param earlier those of the earlier text, in order, as the comparison reads them
     * @param later those of the later text, in order, as the comparison reads them
     */
    record IntoOrOutOf(List<ReadOccurrence> earlier, List<ReadOccurrence> later) implements Moved {}

    /**
     * Two occurrences that pair with none and have the same last segment of their eIds.
     *
     * @param was the occurrence of the earlier text
     * @param is the occurrence of the later text
     * @param wasNum what the num of {@code was} says, as the comparison reads it. Empty if it has
     *     no num.
     * @param isNum the same for {@code is}
     * @param eachAroundPairs whether each occurrence that the two are in pairs
     * @param theOnlyOnes whether no other occurrence that pairs with none has that segment in the
     *     two occurrences that hold the two, the nearest that pair with each other
     * @param words what the two say in their own blocks without their num ({@link Words}). A
     *     function, because the reading is costly: the rule asks it last, only for a pair that
     *     meets the other conditions.
     */
    record Further(
        Occurrence was,
        Occurrence is,
        String wasNum,
        String isNum,
        boolean eachAroundPairs,
        boolean sameCitation,
        boolean theOnlyOnes,
        Supplier<Words> words)
        implements Moved {}

    /** Two occurrences with words found once in each text among those that pair with none. */
    record SameWords(
        Occurrence was,
        Occurrence is,
        int length,
        boolean sameNumberOrListPosition,
        boolean sameCitation,
        boolean hasNumber,
        boolean sameNumberedHolders,
        boolean sameKind)
        implements Moved {}
  }

  /**
   * What two occurrences say in their own blocks without their num.
   *
   * @param same whether the two say the same
   * @param likeness how alike the two are, from 0 to 1 ({@link Likeness#of})
   */
  record Words(boolean same, double likeness) {}

  /**
   * An occurrence that moved pairs with the occurrence that it was.
   *
   * <ul>
   *   <li>Into the occurrence before it, or out of it: two occurrences pair, in order, if they have
   *       the same num, or if neither has a num and they are alike in what they say. For example,
   *       12.4.2.1 stood after 12.4.2 in 2015/1998 until 2021, and is in 12.4.2 since.
   *   <li>By number: two occurrences pair if their numbers cite the same provision, no other
   *       occurrence meets the conditions, and they say the same or are alike from {@link
   *       Likeness#MINIMUM}. For example, the consolidation of 692/2008 of 27 July 2017 has point
   *       3.2.12.2.1.11 of Annex XVIII directly in the annex, and the one of 16 May 2016 has it
   *       four occurrences down. An occurrence without a num pairs this way only if each occurrence
   *       around it pairs.
   *   <li>By words: two occurrences pair if their words have at least 30 characters and occur once
   *       on each side among the occurrences without a pair. An unnumbered occurrence has to be in
   *       a provision with the same number in both texts, unless it is a definition. A list item
   *       can keep its position when the list changes from letters to Roman numerals.
   * </ul>
   *
   * <p>Two occurrences are alike if half or more of all their words are in the two: a likeness of
   * {@link Likeness#MINIMUM} or more. For example, point 6.8.3.6 of 2015/1998, from 7 June 2017 to
   * 15 March 2021, has a likeness of 0.55 and pairs. Point 6.8.3.7 has 0.40 and does not.
   *
   * @param moved the occurrences that can be one occurrence, moved
   */
  @BusinessRule(group = RuleGroup.HOW_TWO_TEXTS_PAIR, name = "moved-occurrence", revision = 5)
  static List<Pair> movedOccurrence(Moved moved) {
    return switch (moved) {
      case Moved.IntoOrOutOf(var earlier, var later) -> {
        var found =
            Likeness.best(
                earlier.size(),
                later.size(),
                (i, j) -> {
                  var was = earlier.get(i);
                  var is = later.get(j);
                  if (was.num().isEmpty() && is.num().isEmpty()) {
                    return Likeness.of(was.words(), is.words());
                  }
                  return was.num().equals(is.num()) ? 1.0 : 0.0;
                });
        var pairs = new ArrayList<Pair>();
        for (var j = 0; j < found.length; j++) {
          if (found[j] >= 0) {
            pairs.add(new Pair(earlier.get(found[j]).occurrence(), later.get(j).occurrence()));
          }
        }
        yield pairs;
      }
      case Moved.SameWords same ->
          same.length() >= 30
                  && same.sameNumberOrListPosition()
                  && same.sameCitation()
                  && (same.hasNumber()
                      || same.sameNumberedHolders()
                      || "definition".equals(same.is().element().attribute("kind")))
                  && same.sameKind()
              ? List.of(new Pair(same.was(), same.is()))
              : List.of();
      case Moved.Further further -> {
        if (!further.theOnlyOnes()
            || !further.wasNum().equals(further.isNum())
            || !further.sameCitation()
            || (further.isNum().isEmpty() && !further.eachAroundPairs())) {
          yield List.of();
        }
        var words = further.words().get();
        yield words.same() || words.likeness() >= Likeness.MINIMUM
            ? List.of(new Pair(further.was(), further.is()))
            : List.of();
      }
    };
  }

  /**
   * A block as the comparison reads it.
   *
   * @param name the name of its element
   * @param words how often each word occurs in what it says
   */
  record ReadBlock(String name, Map<String, Integer> words) {}

  /**
   * Blocks pair with what they were. The blocks are those between two blocks that say the same in
   * both texts, so each of them differs.
   *
   * <ul>
   *   <li>First, blocks that are alike pair, in order. Of the ways to pair them, the one with the
   *       greatest likeness in all wins. For example, a row changed by one word pairs with the row
   *       that it was, not with a row inserted before it.
   *   <li>Then, between two such pairs, the blocks left with the same name pair in order. For
   *       example, the num "12." with the num "13.".
   * </ul>
   *
   * @param from the blocks of the earlier text, as the comparison reads them
   * @param to the blocks of the later text, as the comparison reads them
   * @return for each block of {@code to}, the position in {@code from} of the block that it pairs
   *     with, or -1 if it pairs with none
   */
  @BusinessRule(group = RuleGroup.HOW_TWO_TEXTS_PAIR, name = "blocks-pair-with-what-they-were")
  static int[] blocksPairWithWhatTheyWere(List<ReadBlock> from, List<ReadBlock> to) {
    var sourceOf = new int[to.size()];
    Arrays.fill(sourceOf, -1);
    if ((long) from.size() * to.size() <= Likeness.MOST) {
      Likeness.alike(from, to, sourceOf);
    }
    Likeness.rest(from, to, sourceOf);
    return sourceOf;
  }

  /**
   * The elements that a comparison reads as a sequence of pieces, not as one run of words. They are
   * a table and what is in it: its caption, its rows and groups of rows, its cells, and the lists,
   * occurrences and footnotes in a cell.
   */
  private static final Set<String> PIECES =
      Set.of(
          "table",
          "caption",
          "rowGroup",
          "tr",
          "td",
          "list",
          "occurrence",
          "footnotes",
          "footnote");

  /**
   * A table compares row by row. It is not one run of words: the comparison reads a table, and what
   * is in it, piece by piece. Thus the words deleted from a cell stay in that cell, and a row
   * inserted or deleted whole shows as a row.
   *
   * @param from an element of the earlier text
   * @param to the element of the later text that it pairs with
   * @return whether the comparison reads the two piece by piece
   */
  @BusinessRule(group = RuleGroup.HOW_TWO_TEXTS_PAIR, name = "table-row-by-row")
  static boolean tableRowByRow(Element from, Element to) {
    return from.name().equals(to.name()) && PIECES.contains(to.name());
  }

  /** Returns what {@code earlier} and {@code later} say in their own blocks without the num. */
  static Words words(Occurrence earlier, Occurrence later) {
    var was = said(earlier, Set.of("num"));
    var is = said(later, Set.of("num"));
    return new Words(was.equals(is), Likeness.of(Likeness.words(was), Likeness.words(is)));
  }

  /**
   * Returns {@code eId} without the eId of the occurrence {@code in} that it is in, at its start.
   */
  private static String relative(String eId, @Nullable String in) {
    return in != null && eId.startsWith(in + "/") ? eId.substring(in.length() + 1) : eId;
  }

  /**
   * The tag of a renumbering.
   *
   * @param act the amending act. Null if the tag names none.
   * @param tagId the id of the tag, as the consolidation has it. Null if it has none.
   */
  private record Renumbering(@Nullable String act, @Nullable String tagId) {}

  /** Returns the tags of a renumbering on {@code occurrence} and in its num. */
  private static Set<Renumbering> renumberings(Occurrence occurrence) {
    var found = new HashSet<Renumbering>();
    for (var child : occurrence.element().children()) {
      if (child.name().equals("tag")) {
        add(child, found);
      }
    }
    for (var block : occurrence.blocks()) {
      if (block.name().equals("num")) {
        renumberings(block, found);
      }
    }
    return found;
  }

  private static void renumberings(Element element, Set<Renumbering> found) {
    add(element, found);
    for (var child : element.children()) {
      if (Occurrences.eId(child) == null) {
        renumberings(child, found);
      }
    }
  }

  private static void add(Element element, Set<Renumbering> found) {
    if ("renumbered".equals(element.attribute("modification"))) {
      found.add(new Renumbering(element.attribute("amendingAct"), element.attribute("tagId")));
    }
  }

  /**
   * Returns what {@code occurrence} says in its own blocks, without its num and headings, in lower
   * case. A renumbering changes the num, so two occurrences are alike by the rest.
   */
  static String substantive(Occurrence occurrence) {
    return said(occurrence, TITLES);
  }

  /**
   * Returns what {@code occurrence} says in its own blocks, without the blocks named {@code
   * without}, in lower case.
   */
  private static String said(Occurrence occurrence, Set<String> without) {
    var said = new StringBuilder();
    for (var block : occurrence.blocks()) {
      if (!without.contains(block.name())) {
        said(block, said);
      }
    }
    return said.toString().strip().toLowerCase(Locale.ROOT);
  }

  private static void said(Element element, StringBuilder said) {
    if (element.name().equals("t")) {
      var value = element.attribute("v");
      if (value != null && !value.isBlank()) {
        if (!said.isEmpty()) {
          said.append(' ');
        }
        said.append(value);
      }
      return;
    }
    for (var child : element.children()) {
      if (Occurrences.eId(child) == null) {
        said(child, said);
      }
    }
  }
}
