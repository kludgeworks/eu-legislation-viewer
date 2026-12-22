// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.Pair;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.RenumberedOccurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.Siblings;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.HowTwoTextsPair.SiblingsPairByPlace;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.Test;

/**
 * The sibling rules: one rule alone, and the order in which they apply. The texts are those of the
 * example "A point inserted before renumbered points" (how-two-texts-pair.feature): the Council
 * Resolution on a Model Agreement for a Joint Investigation Team, of 28 January 2022 and of 29
 * April 2026. The later text inserts point 12 and renumbers the points after it.
 */
class SiblingRulesTest {
  private static final String RESOLUTION = "32017G0119";
  private static final String ANNEX = "anx";

  @Test
  void theRenumberedOccurrenceRulePairsAloneWithoutTheOthers() {
    var pairs = new RenumberedOccurrence().pair(siblings(), List.of());
    assertThat(eIds(pairs))
        .contains(
            tuple("anx/pnt_12", "anx/pnt_13"),
            tuple("anx/pnt_13", "anx/pnt_14"),
            tuple("anx/pnt_14", "anx/pnt_15"))
        .doesNotContain(tuple("anx/pnt_12", "anx/pnt_12"));
  }

  @Test
  void theRulesApplyInTheOrderOfTheList() {
    assertThat(HowTwoTextsPair.SIBLINGS)
        .extracting(rule -> rule.getClass().getSimpleName())
        .containsExactly("RenumberedOccurrence", "SiblingsPairByPlace");
  }

  @Test
  void anInsertedPointPairsWithNoneBecauseTheRenumberedPointsPairFirst() {
    var siblings = siblings();
    assertThat(eIds(HowTwoTextsPair.pairs(siblings)))
        .contains(tuple("anx/pnt_12", "anx/pnt_13"))
        .doesNotContain(tuple("anx/pnt_12", "anx/pnt_12"));

    var otherOrder = new ArrayList<>(new SiblingsPairByPlace().pair(siblings, List.of()));
    otherOrder.addAll(new RenumberedOccurrence().pair(siblings, List.copyOf(otherOrder)));
    assertThat(eIds(otherOrder)).contains(tuple("anx/pnt_12", "anx/pnt_12"));
  }

  /** Returns the points of the annex of the two texts, as siblings. */
  private static Siblings siblings() {
    var before = Occurrences.of(LegalTexts.consolidated(RESOLUTION, LocalDate.of(2022, 1, 28)));
    var after = Occurrences.of(LegalTexts.consolidated(RESOLUTION, LocalDate.of(2026, 4, 29)));
    return new Siblings(in(before), in(after), ANNEX, ANNEX);
  }

  private static List<Occurrences.Occurrence> in(Occurrences text) {
    return text.in(ANNEX).stream().map(text::get).filter(Objects::nonNull).toList();
  }

  /** Returns each pair as the eId of the earlier occurrence and the eId of the later occurrence. */
  private static List<Tuple> eIds(List<Pair> pairs) {
    return pairs.stream().map(pair -> tuple(pair.was().eId(), pair.is().eId())).toList();
  }
}
