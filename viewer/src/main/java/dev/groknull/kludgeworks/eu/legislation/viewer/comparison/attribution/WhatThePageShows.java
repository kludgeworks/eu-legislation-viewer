// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Rules of the feature "What the page shows" that are alone at their question: the rules of the
 * summary and the legend.
 */
final class WhatThePageShows {

  private WhatThePageShows() {}

  /**
   * The answer is the act that made every difference, or empty.
   *
   * {@snippet
   *  lang="properties" file="comparison/what-the-page-shows.feature" region="act-that-made-each-difference"
   * }
   *
   * @param madeBy the acts that made each difference that the page shows, empty for a difference
   *     with no known act
   */
  record ActThatMadeEachDifference(List<List<ActIdentifier>> madeBy)
      implements Rule<Optional<ActIdentifier>> {
    ActThatMadeEachDifference {
      madeBy = List.copyOf(madeBy);
    }

    @Override
    public Optional<ActIdentifier> answer() {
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
   * {@snippet
   *  lang="properties" file="comparison/what-the-page-shows.feature" region="legend-names-the-edits-shown"
   * }
   */
  record LegendNamesTheEditsShown(List<LegendNamesTheEditsShown.Shown> shown)
      implements Rule<LegendNamesTheEditsShown.Legend> {
    LegendNamesTheEditsShown {
      shown = List.copyOf(shown);
    }

    /**
     * A difference that the page shows.
     *
     * @param correction whether it is a correction: only corrigenda made it
     */
    @ValueObject
    record Shown(Difference difference, boolean correction) {}

    /** The edits that the legend names. */
    @ValueObject
    record Legend(boolean inserted, boolean deleted, boolean corrected) {}

    @Override
    public Legend answer() {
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
