// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Replaced;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.KeptDeletionPairsFirst;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.Pair;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.RenumberedOccurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.Siblings;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.SiblingsPairByPlace;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.MovedOccurrence.LevelMergedIntoTheOneBefore;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.MovedOccurrence.LocalNumberRefersToItsProvision;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.MovedOccurrence.LocalNumberRefersToItsProvision.Around;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.MovedOccurrence.Moved;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.MovedOccurrence.ReplacedOccurrencePairsByNumber;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.MovedOccurrence.UnnumberedOccurrenceMovesByItsEid;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;

/**
 * Asks the rules about which occurrences of two texts pair. It gives the facts to the rules. It
 * decides nothing about the law. {@link Pairing} keeps the state of one pairing.
 */
@Service
final class PairsOfTwoTexts {
  private final Wording wording;
  private final WordsOfAText words;

  /** Keeps the readers of blocks. */
  PairsOfTwoTexts(Wording wording, WordsOfAText words) {
    this.wording = wording;
    this.words = words;
  }

  /**
   * Pairs the occurrences of {@code after}, the later text, with the occurrences of {@code before}.
   */
  Pairing pairing(Occurrences before, Occurrences after) {
    return pairing(before, after, Set.of());
  }

  /**
   * Pairs the occurrences of the two texts, where {@code replaced} can also pair two occurrences.
   */
  Pairing pairing(Occurrences before, Occurrences after, Set<Replaced> replaced) {
    return Pairing.of(this, before, after, replaced);
  }

  /** Returns the eIds of the occurrences of {@code before} that pair with a kept deletion. */
  Set<String> keptDeletionPairsFirst(Occurrences before, Occurrences after) {
    return new KeptDeletionPairsFirst(before, after).answer();
  }

  /**
   * Returns the pairs among {@code siblings}: those of renumbered-occurrence, then those that
   * siblings-pair-by-place adds to them.
   */
  List<Pair> amongSiblings(Siblings siblings) {
    var renumbered = new RenumberedOccurrence(siblings).answer();
    var pairs = new ArrayList<>(renumbered);
    pairs.addAll(new SiblingsPairByPlace(siblings, renumbered).answer());
    return pairs;
  }

  /**
   * Returns the pairs that the occurrences of {@code moved} make: the rules
   * level-merged-into-the-one-before and moved-occurrence.
   */
  List<Pair> moved(Moved moved) {
    return new LevelMergedIntoTheOneBefore(moved)
        .answer()
        .orElseGet(() -> new MovedOccurrence(moved).answer());
  }

  /** Returns the pair of the rule replaced-occurrence-pairs-by-number, if it gives one. */
  List<Pair> replaced(Moved.Further further) {
    return new ReplacedOccurrencePairsByNumber(further).answer();
  }

  /**
   * Returns whether the numbers of two occurrences cite the same provision.
   *
   * @param num what the num of the later occurrence says, as the comparison reads it
   */
  boolean sameCitation(String num, boolean definition, Supplier<List<Around>> around) {
    return new LocalNumberRefersToItsProvision(num, definition, around).answer();
  }

  /** Returns what an occurrence with the num {@code num} and the eId {@code eId} moves by. */
  String movesBy(String num, String eId) {
    return new UnnumberedOccurrenceMovesByItsEid(num, eId).answer();
  }

  /** Returns how often each word occurs in {@code text}. */
  Map<String, Integer> words(String text) {
    return words.counted(text);
  }

  /** Returns what the num {@code block} says, as the comparison reads it. */
  String num(Element block) {
    return words.num(wording.matched(block));
  }
}
