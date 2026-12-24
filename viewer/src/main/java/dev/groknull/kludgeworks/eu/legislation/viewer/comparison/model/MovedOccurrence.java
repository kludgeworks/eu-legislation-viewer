// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.Pair;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Occurrences.Occurrence;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.Order;

/**
 * An occurrence that moved pairs with the occurrence that it was. The facts are the occurrences
 * that can be one occurrence, moved, in one of four ways. The answer is the pairs that they make.
 *
 * <p>Two occurrences are alike if half or more of all their words are in the two: a likeness of
 * {@link Likeness#MINIMUM} or more. For example, point 6.8.3.6 of 2015/1998, from 7 June 2017 to 15
 * March 2021, has a likeness of 0.55 and pairs. Point 6.8.3.7 has 0.40 and does not.
 *
 * <p>The four ways exclude each other, so the order of the classes changes no result. {@link
 * Pairing} decides which way it asks first.
 */
@Kludgement(group = RuleGroup.HOW_TWO_TEXTS_PAIR)
interface MovedOccurrence extends Rule<MovedOccurrence.Moved, List<Pair>> {

  /**
   * An occurrence as the comparison reads it.
   *
   * @param occurrence the occurrence
   * @param num what its num says, as the comparison reads it. Empty if it has no num.
   * @param words how often each word occurs in its own blocks, without its num and its headings
   */
  @ValueObject
  record ReadOccurrence(Occurrence occurrence, String num, Map<String, Integer> words) {
    public ReadOccurrence {
      words = Map.copyOf(words);
    }
  }

  /**
   * What two occurrences say in their own blocks without their num.
   *
   * @param same whether the two say the same
   * @param likeness how alike the two are, from 0 to 1 ({@link Likeness#of})
   */
  @ValueObject
  record Words(boolean same, double likeness) {}

  /** The occurrences that can be one occurrence, moved. */
  sealed interface Moved {

    /**
     * Occurrences that one text has in an occurrence, and the other text has right after that
     * occurrence, as its siblings. None of them pairs yet.
     *
     * @param earlier those of the earlier text, in order, as the comparison reads them
     * @param later those of the later text, in order, as the comparison reads them
     */
    @ValueObject
    record IntoOrOutOf(List<ReadOccurrence> earlier, List<ReadOccurrence> later) implements Moved {
      public IntoOrOutOf {
        earlier = List.copyOf(earlier);
        later = List.copyOf(later);
      }
    }

    /**
     * An earlier occurrence that pairs with none and stands right after an occurrence that pairs.
     * None of the occurrences in the two lists pairs yet.
     *
     * @param kind the attribute {@code kind} of the earlier occurrence. Empty if it has none.
     * @param num what its num says, as the comparison reads it. Empty if it has no num.
     * @param earlier the occurrences directly in it, in order, as the comparison reads them
     * @param later the occurrences directly in the later occurrence of the pair, in order, as the
     *     comparison reads them
     */
    @ValueObject
    record MergedIntoTheOneBefore(
        String kind, String num, List<ReadOccurrence> earlier, List<ReadOccurrence> later)
        implements Moved {
      public MergedIntoTheOneBefore {
        earlier = List.copyOf(earlier);
        later = List.copyOf(later);
      }
    }

    /**
     * Two occurrences that pair with none and have the same last segment of their eIds.
     *
     * @param was the occurrence of the earlier text
     * @param is the occurrence of the later text
     * @param wasNum what the num of {@code was} says, as the comparison reads it. Empty if it has
     *     no num.
     * @param isNum the same for {@code is}
     * @param eachAroundPairs whether each occurrence that the two are in pairs
     * @param sameCitation whether their numbers cite the same provision ({@link
     *     LocalNumberRefersToItsProvision})
     * @param theOnlyOnes whether no other occurrence that pairs with none has that segment in the
     *     two occurrences that hold the two, the nearest that pair with each other
     * @param words what the two say in their own blocks without their num ({@link Words}). A
     *     function, because the reading is costly: the rule asks it last, only for a pair that
     *     meets the other conditions.
     */
    @ValueObject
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

    /**
     * Two occurrences that pair with none and say the same, without their num and their headings.
     *
     * @param was an occurrence of the earlier text with these words
     * @param is an occurrence of the later text with these words
     * @param length how many characters the words have
     * @param earlierWithTheWords how many occurrences of the earlier text that pair with none have
     *     these words
     * @param laterWithTheWords the same for the later text
     * @param wasAt where {@code was} is
     * @param isAt where {@code is} is
     * @param holdersPair whether the numbered occurrences that hold the two pair with each other
     * @param sameCitation whether their numbers cite the same provision ({@link
     *     LocalNumberRefersToItsProvision})
     * @param sameKind whether the two have the same kind
     */
    @ValueObject
    record SameWords(
        Occurrence was,
        Occurrence is,
        int length,
        int earlierWithTheWords,
        int laterWithTheWords,
        Place wasAt,
        Place isAt,
        boolean holdersPair,
        boolean sameCitation,
        boolean sameKind)
        implements Moved {}

    /**
     * Where an occurrence is, as the comparison reads it.
     *
     * @param num what its num says. Empty if it has no num.
     * @param listKind the kind of the list that it is an item of. Null if it is in no list.
     * @param holderNum what the num of the nearest numbered occurrence that holds it says. Null if
     *     no numbered occurrence holds it.
     * @param position its position in that occurrence. -1 if no numbered occurrence holds it.
     */
    @ValueObject
    record Place(String num, @Nullable String listKind, @Nullable String holderNum, int position) {}
  }

  /**
   * Into the occurrence before it, or out of it: two occurrences pair, in order, if they have the
   * same num, or if neither has a num and they are alike in what they say. For example, 12.4.2.1
   * stood after 12.4.2 in 2015/1998 until 2021, and is in 12.4.2 since.
   */
  @Kludgement(name = "moved-occurrence")
  @Order(10)
  final class MovedIntoOrOutOf implements MovedOccurrence {
    @Override
    public boolean supports(Moved moved) {
      return moved instanceof Moved.IntoOrOutOf;
    }

    @Override
    public List<Pair> answer(Moved moved) {
      var into = (Moved.IntoOrOutOf) moved;
      return inOrder(into.earlier(), into.later());
    }
  }

  /**
   * A level without a number can merge into the level before it. Then the occurrences in it pair
   * with those in that level by number, or by alike words if they have no numbers. For example,
   * Attachment 5-A of 2015/1998 of 16 February 2020 has a level without a number right after the
   * level HOLD BAGGAGE, and the text of 15 March 2021 has its indents in that level.
   */
  @Kludgement(name = "level-merged-into-the-one-before")
  @Order(20)
  final class LevelMergedIntoTheOneBefore implements MovedOccurrence {
    @Override
    public boolean supports(Moved moved) {
      return moved instanceof Moved.MergedIntoTheOneBefore;
    }

    @Override
    public List<Pair> answer(Moved moved) {
      var merged = (Moved.MergedIntoTheOneBefore) moved;
      return "level".equals(merged.kind()) && merged.num().isEmpty()
          ? inOrder(merged.earlier(), merged.later())
          : List.of();
    }
  }

  /**
   * By number: two occurrences pair if their numbers cite the same provision, no other occurrence
   * meets the conditions, and they say the same or are alike from {@link Likeness#MINIMUM}. For
   * example, the consolidation of 692/2008 of 27 July 2017 has point 3.2.12.2.1.11 of Annex XVIII
   * directly in the annex, and the one of 16 May 2016 has it four occurrences down. An occurrence
   * without a num pairs this way only if each occurrence around it pairs.
   */
  @Kludgement(name = "moved-occurrence")
  @Order(30)
  final class MovedByNumber implements MovedOccurrence {
    @Override
    public boolean supports(Moved moved) {
      return moved instanceof Moved.Further;
    }

    @Override
    public List<Pair> answer(Moved moved) {
      var further = (Moved.Further) moved;
      if (!further.theOnlyOnes()
          || !further.wasNum().equals(further.isNum())
          || (further.isNum().isEmpty() && !further.eachAroundPairs())
          || !further.sameCitation()) {
        return List.of();
      }
      var words = further.words().get();
      return words.same() || words.likeness() >= Likeness.MINIMUM
          ? List.of(new Pair(further.was(), further.is()))
          : List.of();
    }
  }

  /**
   * By words: two occurrences pair if their words have at least 30 characters and occur once on
   * each side among the occurrences without a pair. An unnumbered occurrence has to be in a
   * provision with the same number in both texts, unless it is a definition. A list item can keep
   * its position when the list changes from letters to Roman numerals: its holders pair, and it has
   * the same position in them. For example, point 2.5.10 (e) of Annex II of 692/2008 of 31 July
   * 2008 is point (v) on 19 June 2011.
   */
  @Kludgement(name = "moved-occurrence")
  @Order(40)
  final class MovedByWords implements MovedOccurrence {
    @Override
    public List<Pair> answer(Moved moved) {
      var same = (Moved.SameWords) moved;
      var was = same.wasAt();
      var is = same.isAt();
      return same.earlierWithTheWords() == 1
              && same.laterWithTheWords() == 1
              && same.length() >= 30
              && (was.num().equals(is.num()) || keepsItsPosition(same))
              && same.sameCitation()
              && (!is.num().isEmpty()
                  || (was.holderNum() != null && was.holderNum().equals(is.holderNum()))
                  || "definition".equals(same.is().element().attribute("kind")))
              && same.sameKind()
          ? List.of(new Pair(same.was(), same.is()))
          : List.of();
    }

    /** Returns whether a list of letters became Roman numerals, and the item kept its position. */
    private static boolean keepsItsPosition(Moved.SameWords same) {
      return "alpha".equals(same.wasAt().listKind())
          && "roman".equals(same.isAt().listKind())
          && same.holdersPair()
          && same.wasAt().position() >= 0
          && same.wasAt().position() == same.isAt().position();
    }
  }

  /**
   * Returns the pairs of {@code earlier} and {@code later}, in order: two occurrences pair if they
   * have the same num, or if neither has a num and they are alike in what they say.
   */
  private static List<Pair> inOrder(List<ReadOccurrence> earlier, List<ReadOccurrence> later) {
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
    return pairs;
  }

  /**
   * A local number refers to the provision that contains it. So the numbers of two occurrences cite
   * the same provision only if the numbered occurrences around them have the same numbers,
   * outwards, up to two of them that pair or to a number that is not local. A dotted number, for
   * example 6.8.3.6, is not local. The provisions around a definition do not count. For example,
   * point 6.8.5.4 point (b) of 2015/1998 of 7 June 2017 does not cite a point (b) of 29 February
   * 2016. The answer is whether the two numbers cite the same provision, or empty if the rule needs
   * the numbered occurrences around them.
   */
  @Kludgement(group = RuleGroup.HOW_TWO_TEXTS_PAIR, name = "local-number-refers-to-its-provision")
  final class LocalNumberRefersToItsProvision
      implements Rule<LocalNumberRefersToItsProvision.Facts, Optional<Boolean>> {

    /**
     * What the rule reads of two occurrences.
     *
     * @param num what the num of the later occurrence says, as the comparison reads it. Empty if it
     *     has no num.
     * @param definition whether the later occurrence is a definition
     * @param around the numbered occurrences around the two, the nearest first, up to the step
     *     where one of the two has none. Null if the rule did not ask for them.
     */
    @ValueObject
    record Facts(String num, boolean definition, @Nullable List<Around> around) {
      Facts {
        around = around == null ? null : List.copyOf(around);
      }
    }

    /**
     * Two numbered occurrences, one around each of two occurrences, at the same step outwards.
     *
     * @param earlierNum what the num of the one around the earlier occurrence says. Null if the
     *     earlier occurrence has no more numbered occurrences around it.
     * @param laterNum the same for the later occurrence
     * @param pair whether the two pair with each other
     */
    @ValueObject
    record Around(@Nullable String earlierNum, @Nullable String laterNum, boolean pair) {}

    @Override
    public Optional<Boolean> answer(LocalNumberRefersToItsProvision.Facts facts) {
      if (dotted(facts.num()) || facts.definition()) {
        return Optional.of(true);
      }
      var around = facts.around();
      if (around == null) {
        return Optional.empty();
      }
      for (var each : around) {
        var earlier = each.earlierNum();
        var later = each.laterNum();
        if (earlier == null || later == null || (!each.pair() && !earlier.equals(later))) {
          return Optional.of(false);
        }
        if (each.pair() || dotted(later)) {
          return Optional.of(true);
        }
      }
      return Optional.of(true);
    }

    /** Returns whether {@code num} has two or more runs of digits with a dot between each two. */
    private static boolean dotted(String num) {
      var dot = false;
      var digit = false;
      for (var i = 0; i < num.length(); i++) {
        var c = num.charAt(i);
        if (c >= '0' && c <= '9') {
          digit = true;
        } else if (c == '.' && digit) {
          dot = true;
          digit = false;
        } else {
          return false;
        }
      }
      return dot && digit;
    }
  }

  /**
   * An occurrence without a number moves by its eId: at a different place, it pairs only with an
   * occurrence whose eId ends the same. For example, level_3 of Attachment 6-F of 2015/1998. The
   * facts are its num, as the comparison reads it, and its eId. The answer is what it pairs by: its
   * num, else the last part of its eId.
   */
  @Kludgement(group = RuleGroup.HOW_TWO_TEXTS_PAIR, name = "unnumbered-occurrence-moves-by-its-eid")
  final class UnnumberedOccurrenceMovesByItsEid
      implements Rule<UnnumberedOccurrenceMovesByItsEid.Facts, String> {

    /**
     * What the rule reads of an occurrence.
     *
     * @param num what its num says, as the comparison reads it. Empty if it has no num.
     * @param eId its eId
     */
    @ValueObject
    record Facts(String num, String eId) {}

    @Override
    public String answer(UnnumberedOccurrenceMovesByItsEid.Facts facts) {
      return facts.num().isEmpty()
          ? facts.eId().substring(facts.eId().lastIndexOf('/') + 1)
          : "number:" + facts.num();
    }
  }
}
