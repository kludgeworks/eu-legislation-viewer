// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.KeptDeletionPairsFirst;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.Pair;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.SiblingRule;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.Siblings;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.MovedOccurrence.LocalNumberRefersToItsProvision;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.MovedOccurrence.Moved;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.MovedOccurrence.UnnumberedOccurrenceMovesByItsEid;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.plugin.core.PluginRegistry;
import org.springframework.stereotype.Service;

/**
 * Asks the rules about which occurrences of two texts pair. It gives the facts to the rules. It
 * decides nothing about the law. {@link Pairing} keeps the state of one pairing.
 */
@Service
final class PairsOfTwoTexts {
  private final KeptDeletionPairsFirst keptDeletion;
  private final List<SiblingRule> siblings;
  private final PluginRegistry<MovedOccurrence, Moved> moved;
  private final LocalNumberRefersToItsProvision localNumber;
  private final UnnumberedOccurrenceMovesByItsEid unnumbered;
  private final Wording wording;
  private final WordsOfAText words;

  /**
   * Keeps the rules. Spring sorts the rules of a point by their order.
   *
   * @param keptDeletion the rule kept-deletion-pairs-first
   * @param siblings the sibling rules
   * @param moved the cases of moved-occurrence
   * @param localNumber the rule local-number-refers-to-its-provision
   * @param unnumbered the rule unnumbered-occurrence-moves-by-its-eid
   * @param wording the reader of blocks
   * @param words the rules about what the comparison reads
   */
  PairsOfTwoTexts(
      KeptDeletionPairsFirst keptDeletion,
      List<SiblingRule> siblings,
      List<MovedOccurrence> moved,
      LocalNumberRefersToItsProvision localNumber,
      UnnumberedOccurrenceMovesByItsEid unnumbered,
      Wording wording,
      WordsOfAText words) {
    this.keptDeletion = keptDeletion;
    this.siblings = List.copyOf(siblings);
    this.moved = PluginRegistry.of(moved);
    this.localNumber = localNumber;
    this.unnumbered = unnumbered;
    this.wording = wording;
    this.words = words;
  }

  /**
   * Pairs the occurrences of {@code after}, the later text, with the occurrences of {@code before}.
   */
  Pairing pairing(Occurrences before, Occurrences after) {
    return Pairing.of(this, before, after);
  }

  /** Returns the eIds of the occurrences of {@code before} that pair with a kept deletion. */
  Set<String> keptDeletionPairsFirst(Occurrences before, Occurrences after) {
    return keptDeletion.answer(new KeptDeletionPairsFirst.Facts(before, after));
  }

  /**
   * Returns the pairs among {@code siblings} that the sibling rules make, in their order. Each rule
   * gets a copy of the pairs so far, and its pairs are added. A rule that does not apply to those
   * facts adds no pairs.
   */
  List<Pair> amongSiblings(Siblings siblings) {
    var pairs = new ArrayList<Pair>();
    for (var rule : this.siblings) {
      var facts = new SiblingRule.Facts(siblings, List.copyOf(pairs));
      if (rule.supports(facts)) {
        pairs.addAll(rule.answer(facts));
      }
    }
    return pairs;
  }

  /** Returns the pairs that the occurrences of {@code moved} make: the rule moved-occurrence. */
  List<Pair> moved(Moved moved) {
    return this.moved.getRequiredPluginFor(moved).answer(moved);
  }

  /**
   * Returns whether the numbers of two occurrences cite the same provision, or empty if the rule
   * needs the numbered occurrences around them.
   */
  Optional<Boolean> sameCitation(LocalNumberRefersToItsProvision.Facts facts) {
    return localNumber.answer(facts);
  }

  /** Returns what an occurrence with the num {@code num} and the eId {@code eId} moves by. */
  String movesBy(String num, String eId) {
    return unnumbered.answer(new UnnumberedOccurrenceMovesByItsEid.Facts(num, eId));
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
