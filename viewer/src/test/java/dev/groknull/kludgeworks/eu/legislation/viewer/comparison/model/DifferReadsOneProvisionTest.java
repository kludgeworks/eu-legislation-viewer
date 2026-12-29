// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.JANUARY;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.MARCH;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.OCTOBER;
import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage.Citation;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Tests what {@link Differ} reads of one provision for the page of an act: its citation, its
 * wording in two texts, and its eId in a different text.
 */
class DifferReadsOneProvisionTest {
  private static final Differ DIFFER = ComparisonServices.get(Differ.class);
  private static final String POINT_C = "anx/pnt_8.1.2.3/pnt_c";

  @Test
  void citesAKeptDeletionByItsOwnNum() {
    // The text keeps point 6.8.5.5 only as a deletion.
    assertThat(DIFFER.citation(OCTOBER, LegalTexts.tagging(OCTOBER), "anx/pnt_6.8.5.5", true))
        .hasValue(new Citation("level", "6.8.5.5"));
    assertThat(DIFFER.citation(OCTOBER, LegalTexts.tagging(OCTOBER), "anx/pnt_6.8.5.5", false))
        .isEmpty();
  }

  @Test
  void citesALiveProvision() {
    assertThat(DIFFER.citation(OCTOBER, LegalTexts.tagging(OCTOBER), POINT_C, false))
        .hasValue(new Citation("point", "(c)"));
  }

  @Test
  void citesANumWithoutItsFullStop() {
    var text = BuiltTexts.text("05.20", "02008R0692-20110619");
    assertThat(DIFFER.citation(text, LegalTexts.tagging(text), "anx/anx_IX/pnt_B", false))
        .hasValue(new Citation("level", "B"));
    assertThat(DIFFER.citation("level", " B. ")).isEqualTo(new Citation("level", "B"));
  }

  @Test
  void findsTheEIdOfAPointThatALaterTextPutInAList() {
    var june2017 = BuiltTexts.text("05.56", "02015R1998-20170607");
    assertThat(
            DIFFER.eIdInTheOther(
                june2017,
                LegalTexts.tagging(june2017),
                OCTOBER,
                LegalTexts.tagging(OCTOBER),
                "anx/pnt_6.8.3/list_1/pnt_6.8.3.6",
                true,
                Set.of()))
        .hasValue("anx/pnt_6.8.3.6");
    assertThat(
            DIFFER.eIdInTheOther(
                june2017,
                LegalTexts.tagging(june2017),
                OCTOBER,
                LegalTexts.tagging(OCTOBER),
                "anx/pnt_6.8.3.6",
                false,
                Set.of()))
        .hasValue("anx/pnt_6.8.3/list_1/pnt_6.8.3.6");
  }

  @Test
  void givesTheTitleInBothTexts() {
    var titles = DIFFER.titles(MARCH, OCTOBER);
    assertThat(titles.before()).extracting(Element::name).isEqualTo("longTitle");
    assertThat(titles.after()).extracting(Element::name).isEqualTo("longTitle");
  }

  @Test
  void pairsAProvisionWithWhatItWas() {
    var paired =
        DIFFER.paired(
            MARCH,
            LegalTexts.tagging(MARCH),
            OCTOBER,
            LegalTexts.tagging(OCTOBER),
            POINT_C,
            Set.of());
    assertThat(paired.before()).isNotNull().isNotEqualTo(paired.after());
    assertThat(paired.after()).isNotNull();
  }

  @Test
  void givesOneSideOfAnInsertionAndOfADeletion() {
    var differences = Comparing.differences(DIFFER, JANUARY, OCTOBER).differences();
    for (var kind : Difference.Kind.values()) {
      var difference =
          differences.stream().filter(each -> each.kind() == kind).findFirst().orElseThrow();
      var wording =
          DIFFER.wording(
              JANUARY,
              LegalTexts.tagging(JANUARY),
              OCTOBER,
              LegalTexts.tagging(OCTOBER),
              difference,
              Set.of());
      assertThat(wording.before() != null)
          .as("%s has an earlier side", kind)
          .isEqualTo(kind != Difference.Kind.INSERTED);
      assertThat(wording.after() != null)
          .as("%s has a later side", kind)
          .isEqualTo(kind != Difference.Kind.DELETED);
    }
  }
}
