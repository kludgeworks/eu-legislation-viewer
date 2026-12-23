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
import java.util.function.Supplier;
import org.springframework.core.annotation.Order;

/**
 * An occurrence that moved pairs with the occurrence that it was. The facts are the occurrences
 * that can be one occurrence, moved, in one of three ways. The answer is the pairs that they make.
 *
 * <p>Two occurrences are alike if half or more of all their words are in the two: a likeness of
 * {@link Likeness#MINIMUM} or more. For example, point 6.8.3.6 of 2015/1998, from 7 June 2017 to 15
 * March 2021, has a likeness of 0.55 and pairs. Point 6.8.3.7 has 0.40 and does not.
 *
 * <p>The three ways exclude each other, so the order of the classes changes no result. {@link
 * Pairing} decides which way it asks first.
 */
@Kludgement(group = RuleGroup.HOW_TWO_TEXTS_PAIR, name = "moved-occurrence")
interface MovedOccurrence extends Rule<MovedOccurrence.Moved, List<Pair>> {

  /**
   * An occurrence as the comparison reads it.
   *
   * @param occurrence the occurrence
   * @param num what its num says, as the comparison reads it. Empty if it has no num.
   * @param words how often each word occurs in its own blocks, without its num and its headings
   */
  record ReadOccurrence(Occurrence occurrence, String num, Map<String, Integer> words) {}

  /**
   * What two occurrences say in their own blocks without their num.
   *
   * @param same whether the two say the same
   * @param likeness how alike the two are, from 0 to 1 ({@link Likeness#of})
   */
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
   * Into the occurrence before it, or out of it: two occurrences pair, in order, if they have the
   * same num, or if neither has a num and they are alike in what they say. For example, 12.4.2.1
   * stood after 12.4.2 in 2015/1998 until 2021, and is in 12.4.2 since.
   */
  @Order(10)
  final class MovedIntoOrOutOf implements MovedOccurrence {
    @Override
    public boolean supports(Moved moved) {
      return moved instanceof Moved.IntoOrOutOf;
    }

    @Override
    public List<Pair> answer(Moved moved) {
      var into = (Moved.IntoOrOutOf) moved;
      var earlier = into.earlier();
      var later = into.later();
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
  }

  /**
   * By number: two occurrences pair if their numbers cite the same provision, no other occurrence
   * meets the conditions, and they say the same or are alike from {@link Likeness#MINIMUM}. For
   * example, the consolidation of 692/2008 of 27 July 2017 has point 3.2.12.2.1.11 of Annex XVIII
   * directly in the annex, and the one of 16 May 2016 has it four occurrences down. An occurrence
   * without a num pairs this way only if each occurrence around it pairs.
   */
  @Order(20)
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
          || !further.sameCitation()
          || (further.isNum().isEmpty() && !further.eachAroundPairs())) {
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
   * its position when the list changes from letters to Roman numerals.
   */
  @Order(30)
  final class MovedByWords implements MovedOccurrence {
    @Override
    public List<Pair> answer(Moved moved) {
      var same = (Moved.SameWords) moved;
      return same.length() >= 30
              && same.sameNumberOrListPosition()
              && same.sameCitation()
              && (same.hasNumber()
                  || same.sameNumberedHolders()
                  || "definition".equals(same.is().element().attribute("kind")))
              && same.sameKind()
          ? List.of(new Pair(same.was(), same.is()))
          : List.of();
    }
  }
}
