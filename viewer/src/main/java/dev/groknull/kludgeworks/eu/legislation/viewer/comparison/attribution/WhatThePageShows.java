// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Rules of the feature "What the page shows" that are alone at their question: the rules of the
 * summary and the legend. {@link TheChangesOfAnAct#summary} asks them.
 */
final class WhatThePageShows {

  private WhatThePageShows() {}

  /**
   * If one known act made every difference, the summary names it. If a difference has no known act,
   * or more than one act made the differences, the summary names no act. The facts are the acts
   * that made each difference that the page shows, empty for a difference with no known act. The
   * answer is the act that made every difference, or empty.
   */
  @Kludgement(group = RuleGroup.WHAT_THE_PAGE_SHOWS, name = "act-that-made-each-difference")
  static final class ActThatMadeEachDifference
      implements Rule<List<List<ActIdentifier>>, Optional<ActIdentifier>> {
    @Override
    public Optional<ActIdentifier> answer(List<List<ActIdentifier>> madeBy) {
      var acts = new LinkedHashSet<ActIdentifier>();
      for (var each : madeBy) {
        if (each.isEmpty()) {
          return Optional.empty();
        }
        acts.addAll(each);
      }
      return acts.size() == 1 ? Optional.of(acts.getFirst()) : Optional.empty();
    }
  }

  /**
   * The legend names inserted words, deleted words and the words of a correction, each only if the
   * page shows some. An inserted occurrence shows all its words inserted, and a deleted occurrence
   * shows all its words deleted. The inserted and deleted words of a correction count only as the
   * words of a correction. The facts are the differences that the page shows.
   */
  @Kludgement(group = RuleGroup.WHAT_THE_PAGE_SHOWS, name = "legend-names-the-edits-shown")
  static final class LegendNamesTheEditsShown
      implements Rule<List<LegendNamesTheEditsShown.Shown>, LegendNamesTheEditsShown.Legend> {

    /**
     * A difference that the page shows.
     *
     * @param difference the difference
     * @param correction whether it is a correction: only corrigenda made it
     */
    @ValueObject
    record Shown(Difference difference, boolean correction) {}

    /**
     * The edits that the legend names.
     *
     * @param inserted whether the page shows inserted words
     * @param deleted whether the page shows deleted words
     * @param corrected whether the page shows the words of a correction
     */
    @ValueObject
    record Legend(boolean inserted, boolean deleted, boolean corrected) {}

    @Override
    public Legend answer(List<Shown> shown) {
      var inserted = false;
      var deleted = false;
      var corrected = false;
      for (var each : shown) {
        var difference = each.difference();
        if (each.correction()) {
          corrected = true;
        } else {
          inserted |= difference.kind() == Kind.INSERTED || difference.inserted() > 0;
          deleted |= difference.kind() == Kind.DELETED || difference.deleted() > 0;
        }
      }
      return new Legend(inserted, deleted, corrected);
    }
  }
}
