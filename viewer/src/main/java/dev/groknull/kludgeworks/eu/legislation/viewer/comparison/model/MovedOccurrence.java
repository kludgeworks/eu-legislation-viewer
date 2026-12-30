// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Replaced;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.Pair;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Occurrences.Occurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The four ways exclude each other, so the order of the cases changes no result. A level merged
 * into the one before is the rule {@link LevelMergedIntoTheOneBefore}.
 *
 * {@snippet
 *  lang="properties" file="comparison/how-two-texts-pair.feature" region="moved-occurrence"}
 */
record MovedOccurrence(MovedOccurrence.Moved moved) implements Rule<List<Pair>> {

  /**
   * An occurrence as the comparison reads it.
   *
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
     * @param wasNum what the num of {@code was} says, as the comparison reads it. Empty if it has
     *     no num.
     * @param isNum the same for {@code is}
     * @param sameCitation whether their numbers cite the same provision ({@link
     *     LocalNumberRefersToItsProvision})
     * @param theOnlyOnes whether no other occurrence that pairs with none has that segment in the
     *     two occurrences that hold the two, the nearest that pair with each other. A function,
     *     because the answer is costly: the rule asks it only for a pair that meets the other
     *     conditions that need no words.
     * @param words what the two say in their own blocks without their num ({@link Words}). A
     *     function, because the reading is costly: the rule asks it last, only for a pair that
     *     meets the other conditions.
     * @param replacements the replacements that Cellar records at {@code was} or at {@code is}
     */
    @ValueObject
    record Further(
        Occurrence was,
        Occurrence is,
        String wasNum,
        String isNum,
        boolean eachAroundPairs,
        boolean sameCitation,
        Supplier<Boolean> theOnlyOnes,
        Supplier<Words> words,
        List<Replaced> replacements)
        implements Moved {
      public Further {
        replacements = List.copyOf(replacements);
      }
    }

    /**
     * Two occurrences that pair with none and say the same, without their num and their headings.
     *
     * @param length how many characters the words have
     * @param earlierWithTheWords how many occurrences of the earlier text that pair with none have
     *     these words
     * @param wasAt where {@code was} is
     * @param isAt where {@code is} is
     * @param sameCitation whether their numbers cite the same provision ({@link
     *     LocalNumberRefersToItsProvision})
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

  @Override
  public List<Pair> answer() {
    if (moved instanceof Moved.IntoOrOutOf into) {
      return HowTwoTextsPair.inOrder(into.earlier(), into.later());
    }
    if (moved instanceof Moved.Further further) {
      return byNumber(further);
    }
    var same = (Moved.SameWords) moved;
    var was = same.wasAt();
    var is = same.isAt();
    var holderNum = was.holderNum();
    return same.earlierWithTheWords() == 1
            && same.laterWithTheWords() == 1
            && same.length() >= 30
            && (was.num().equals(is.num()) || keepsItsPosition(same))
            && same.sameCitation()
            && (!is.num().isEmpty()
                || (holderNum != null && holderNum.equals(is.holderNum()))
                || "definition".equals(same.is().element().attribute("kind")))
            && same.sameKind()
        ? List.of(new Pair(same.was(), same.is()))
        : List.of();
  }

  /** Returns the pair of a further move by number, if the two occurrences meet the conditions. */
  private static List<Pair> byNumber(Moved.Further further) {
    if (!further.wasNum().equals(further.isNum())
        || (further.isNum().isEmpty() && !further.eachAroundPairs())
        || !further.sameCitation()
        || !further.theOnlyOnes().get()) {
      return List.of();
    }
    var words = further.words().get();
    return words.same() || words.likeness() >= Likeness.MINIMUM
        ? List.of(new Pair(further.was(), further.is()))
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

  /**
   * {@snippet
   *  lang="properties" file="comparison/how-two-texts-pair.feature" region="level-merged-into-the-one-before"
   * }
   */
  record LevelMergedIntoTheOneBefore(Moved moved) implements Rule<Optional<List<Pair>>> {
    @Override
    public Optional<List<Pair>> answer() {
      if (!(moved instanceof Moved.MergedIntoTheOneBefore merged)) {
        return Optional.empty();
      }
      return Optional.of(
          "level".equals(merged.kind()) && merged.num().isEmpty()
              ? HowTwoTextsPair.inOrder(merged.earlier(), merged.later())
              : List.of());
    }
  }

  /**
   * Cellar records one replacement of the provision at the two places, so the different words do
   * not make two provisions.
   *
   * {@snippet
   *  lang="properties" file="comparison/how-two-texts-pair.feature" region="replaced-occurrence-pairs"
   * }
   */
  record ReplacedOccurrencePairs(Moved.Further further) implements Rule<List<Pair>> {
    @Override
    public List<Pair> answer() {
      var was = further.was().eId();
      var is = further.is().eId();
      return !was.equals(is)
              && was.substring(was.lastIndexOf('/') + 1)
                  .equals(is.substring(is.lastIndexOf('/') + 1))
              && further.replacements().stream()
                  .anyMatch(each -> each.places().equals(Set.of(was, is)))
          ? List.of(new Pair(further.was(), further.is()))
          : List.of();
    }
  }

  /**
   * The numbered occurrences around the two count outwards, up to two of them that pair or to a
   * number that is not local.
   *
   * {@snippet
   *  lang="properties" file="comparison/how-two-texts-pair.feature" region="local-number-refers-to-its-provision"
   * }
   *
   * @param num what the num of the later occurrence says, as the comparison reads it. Empty if it
   *     has no num.
   * @param around the numbered occurrences around the two, the nearest first, up to the step where
   *     one of the two has none. A Supplier, because the reading is costly: the rule reads it only
   *     for a local number of an occurrence that is not a definition.
   */
  record LocalNumberRefersToItsProvision(
      String num, boolean definition, Supplier<List<Around>> around) implements Rule<Boolean> {

    /**
     * Two numbered occurrences, one around each of two occurrences, at the same step outwards.
     *
     * @param earlierNum what the num of the one around the earlier occurrence says. Null if the
     *     earlier occurrence has no more numbered occurrences around it.
     */
    @ValueObject
    record Around(@Nullable String earlierNum, @Nullable String laterNum, boolean pair) {}

    @Override
    public Boolean answer() {
      if (dotted(num) || definition) {
        return true;
      }
      for (var each : around.get()) {
        var earlier = each.earlierNum();
        var later = each.laterNum();
        if (earlier == null || later == null || (!each.pair() && !earlier.equals(later))) {
          return false;
        }
        if (each.pair() || dotted(later)) {
          return true;
        }
      }
      return true;
    }

    /**
     * Returns whether {@code number} has two or more runs of digits with a dot between each two.
     */
    private static boolean dotted(String number) {
      var dot = false;
      var digit = false;
      for (var i = 0; i < number.length(); i++) {
        var c = number.charAt(i);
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
   * {@snippet
   *  lang="properties" file="comparison/how-two-texts-pair.feature" region="unnumbered-occurrence-moves-by-its-eid"
   * }
   *
   * @param num what its num says, as the comparison reads it. Empty if it has no num.
   */
  record UnnumberedOccurrenceMovesByItsEid(String num, String eId) implements Rule<String> {
    @Override
    public String answer() {
      return num.isEmpty() ? lastSegment(eId) : "number:" + num;
    }

    private static String lastSegment(String path) {
      return path.substring(path.lastIndexOf('/') + 1);
    }
  }
}
