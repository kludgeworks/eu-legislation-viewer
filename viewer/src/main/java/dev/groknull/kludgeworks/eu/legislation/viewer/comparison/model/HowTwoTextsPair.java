// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleForm;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Occurrences.Occurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.TwoElements;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.Order;

/**
 * The feature "How the occurrences of two texts pair": one class for each of its rules, and the
 * rule points {@link SiblingRule} and {@link MovedOccurrence}. A rule reads facts and gives one new
 * fact: the pairs that it makes, or the occurrences that pair with a kept deletion. It does not
 * call another rule. {@link PairsOfTwoTexts} asks the rules about occurrences, and {@link Pairing}
 * applies them in order. {@link EditsOfAnOccurrence} asks the rule about tables, and {@link Pieces}
 * the rule about blocks.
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
  @ValueObject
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
   * @param earlierWords how often each word occurs in what each earlier occurrence says, without
   *     its num and its headings
   * @param laterWords how often each word occurs in what each later occurrence says, without its
   *     num and its headings
   */
  @ValueObject
  record Siblings(
      List<Occurrence> earlier,
      List<Occurrence> later,
      @Nullable String earlierIn,
      @Nullable String laterIn,
      Supplier<List<Map<String, Integer>>> earlierWords,
      Supplier<List<Map<String, Integer>>> laterWords) {

    Siblings {
      earlier = List.copyOf(earlier);
      later = List.copyOf(later);
    }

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
   * <p>The facts are the occurrences of the two texts. The answer is the eIds of the occurrences of
   * the earlier text that pair with a kept deletion.
   */
  @Kludgement(group = RuleGroup.HOW_TWO_TEXTS_PAIR, name = "kept-deletion-pairs-first")
  static final class KeptDeletionPairsFirst
      implements Rule<KeptDeletionPairsFirst.Facts, Set<String>> {

    /**
     * What the rule reads.
     *
     * @param before the occurrences of the earlier text
     * @param after the occurrences of the later text
     */
    @ValueObject
    record Facts(Occurrences before, Occurrences after) {}

    @Override
    public Set<String> answer(KeptDeletionPairsFirst.Facts facts) {
      var before = facts.before();
      var after = facts.after();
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
  }

  /**
   * The rule point of how siblings pair: the occurrences in two occurrences that pair. Each rule
   * gets the pairs of the rules before it, and gives only the pairs that it adds ({@link
   * PairsOfTwoTexts}). The order is important: an earlier sibling that pairs with a renumbered
   * occurrence does not also pair by its place.
   */
  @Kludgement(group = RuleGroup.HOW_TWO_TEXTS_PAIR, form = RuleForm.IN_TURN)
  interface SiblingRule extends Rule<SiblingRule.Facts, List<Pair>> {

    /**
     * What a sibling rule reads.
     *
     * @param siblings the occurrences to pair
     * @param sofar the pairs that the rules before it made
     */
    @ValueObject
    record Facts(Siblings siblings, List<Pair> sofar) {
      public Facts {
        sofar = List.copyOf(sofar);
      }
    }
  }

  /**
   * An occurrence that an act newly renumbered pairs with the earlier occurrence that it was. That
   * occurrence has another eId, and says the same or is alike from {@link Likeness#MINIMUM},
   * without its num and its headings. Renumbering keeps the order of the occurrences, so these
   * pairs are in order, with the greatest likeness in all.
   */
  @Order(10)
  @Kludgement(name = "renumbered-occurrence")
  static final class RenumberedOccurrence implements SiblingRule {
    @Override
    public List<Pair> answer(SiblingRule.Facts facts) {
      var siblings = facts.siblings();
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
      var earlierWords = siblings.earlierWords().get();
      var laterSaid = candidates.stream().map(j -> substantive(later.get(j))).toList();
      var allLaterWords = siblings.laterWords().get();
      var laterWords = candidates.stream().map(allLaterWords::get).toList();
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
   * that pairs with a kept deletion ({@link KeptDeletionPairsFirst}).
   *
   * <ul>
   *   <li>The place of the occurrence around it does not count. Thus the occurrences in a
   *       renumbered occurrence, or in an occurrence that moved, still pair.
   *   <li>The words of the occurrence do not count. Thus an occurrence that an act replaced where
   *       it stands pairs with what it was.
   * </ul>
   */
  @Order(20)
  @Kludgement(name = "siblings-pair-by-place")
  static final class SiblingsPairByPlace implements SiblingRule {
    @Override
    public List<Pair> answer(SiblingRule.Facts facts) {
      var siblings = facts.siblings();
      var taken = new HashSet<String>();
      for (var pair : facts.sofar()) {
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
   * A block as the comparison reads it.
   *
   * @param name the name of its element
   * @param words how often each word occurs in what it says
   */
  @ValueObject
  record ReadBlock(String name, Map<String, Integer> words) {
    ReadBlock {
      words = Map.copyOf(words);
    }
  }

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
   * <p>The facts are the blocks of the two texts, as the comparison reads them. The answer is, for
   * each block of the later text, the position of the block of the earlier text that it pairs with,
   * or -1 if it pairs with none.
   */
  @Kludgement(group = RuleGroup.HOW_TWO_TEXTS_PAIR, name = "blocks-pair-with-what-they-were")
  static final class BlocksPairWithWhatTheyWere
      implements Rule<BlocksPairWithWhatTheyWere.Facts, int[]> {

    /**
     * What the rule reads.
     *
     * @param from the blocks of the earlier text, as the comparison reads them
     * @param to the blocks of the later text, as the comparison reads them
     */
    @ValueObject
    record Facts(List<ReadBlock> from, List<ReadBlock> to) {
      Facts {
        from = List.copyOf(from);
        to = List.copyOf(to);
      }
    }

    @Override
    public int[] answer(BlocksPairWithWhatTheyWere.Facts facts) {
      var from = facts.from();
      var to = facts.to();
      var sourceOf = new int[to.size()];
      Arrays.fill(sourceOf, -1);
      if ((long) from.size() * to.size() <= Likeness.MOST) {
        Likeness.alike(from, to, sourceOf);
      }
      Likeness.rest(from, to, sourceOf);
      return sourceOf;
    }
  }

  /**
   * A table compares row by row. It is not one run of words: the comparison reads a table, and what
   * is in it, piece by piece. Thus the words deleted from a cell stay in that cell, and a row
   * inserted or deleted whole shows as a row.
   *
   * <p>The facts are an element of the earlier text and the element of the later text that it pairs
   * with. The answer is whether the comparison reads the two piece by piece.
   */
  @Kludgement(group = RuleGroup.HOW_TWO_TEXTS_PAIR, name = "table-row-by-row")
  static final class TableRowByRow implements Rule<TwoElements, Boolean> {
    /**
     * The elements that a comparison reads as a sequence of pieces, not as one run of words. They
     * are a table and what is in it: its caption, its rows and groups of rows, its cells, and the
     * lists, occurrences and footnotes in a cell.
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

    @Override
    public Boolean answer(TwoElements elements) {
      return elements.was().name().equals(elements.is().name())
          && PIECES.contains(elements.is().name());
    }
  }

  /**
   * Returns what {@code earlier} and {@code later} say in their own blocks without the num, with
   * the words that {@code counted} counts.
   */
  static MovedOccurrence.Words words(
      Occurrence earlier, Occurrence later, Function<String, Map<String, Integer>> counted) {
    var was = said(earlier, Set.of("num"));
    var is = said(later, Set.of("num"));
    return new MovedOccurrence.Words(
        was.equals(is), Likeness.of(counted.apply(was), counted.apply(is)));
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
  @ValueObject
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
