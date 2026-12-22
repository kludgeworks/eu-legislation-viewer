// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Divergence.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheTextAndTheLawOnADay.Differs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheTextAndTheLawOnADay.PendingAmendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheTextAndTheLawOnADay.ProspectiveAmendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The rules of how the text differs from the law at a place ({@link
 * TheTextAndTheLawOnADay#PLACE_DIVERGENCE}), each alone and in their order. The dates are those of
 * the examples of the feature: 2017/815 in 2015/1998 and 2017/2226 in 767/2008.
 */
class PlaceDivergenceRulesTest {

  private static final ActDate JUNE_1_2017 = applies(LocalDate.of(2017, 6, 1));
  private static final Version JUNE_7_2017 = version(LocalDate.of(2017, 6, 7));
  private static final ActDate OCTOBER_12_2025 = applies(LocalDate.of(2025, 10, 12));
  private static final Version DECEMBER_29_2017 = version(LocalDate.of(2017, 12, 29));

  @Test
  void aPlaceDateBeforeTheVersionDateIsPendingUntilTheVersionDate() {
    assertThat(new PendingAmendment().at(JUNE_1_2017, JUNE_7_2017))
        .hasValue(
            new Differs(
                Kind.PENDING,
                JUNE_1_2017,
                JUNE_7_2017,
                LocalDate.of(2017, 6, 1),
                LocalDate.of(2017, 6, 7)));
    assertThat(new PendingAmendment().at(OCTOBER_12_2025, DECEMBER_29_2017)).isEmpty();
  }

  @Test
  void aPlaceOfAnActThatNoVersionIncludesIsPendingFromItsPlaceDate() {
    assertThat(new PendingAmendment().at(JUNE_1_2017, null))
        .hasValue(new Differs(Kind.PENDING, JUNE_1_2017, null, LocalDate.of(2017, 6, 1), null));
    assertThat(new PendingAmendment().at(null, JUNE_7_2017)).isEmpty();
  }

  @Test
  void aPlaceDateAfterTheVersionDateIsProspectiveUntilThePlaceDate() {
    assertThat(new ProspectiveAmendment().at(OCTOBER_12_2025, DECEMBER_29_2017))
        .hasValue(
            new Differs(
                Kind.PROSPECTIVE,
                OCTOBER_12_2025,
                DECEMBER_29_2017,
                LocalDate.of(2017, 12, 29),
                LocalDate.of(2025, 10, 12)));
    assertThat(new ProspectiveAmendment().at(JUNE_1_2017, JUNE_7_2017)).isEmpty();
    assertThat(new ProspectiveAmendment().at(JUNE_1_2017, null)).isEmpty();
  }

  @Test
  void thePendingRuleComesBeforeTheProspectiveRule() {
    assertThat(TheTextAndTheLawOnADay.PLACE_DIVERGENCE)
        .extracting(Object::getClass)
        .containsExactly(PendingAmendment.class, ProspectiveAmendment.class);
  }

  @Test
  void thePlaceDivergenceIsTheAnswerOfTheFirstRuleThatApplies() {
    assertThat(TheTextAndTheLawOnADay.placeDivergence(JUNE_1_2017, JUNE_7_2017))
        .map(Differs::kind)
        .hasValue(Kind.PENDING);
    assertThat(TheTextAndTheLawOnADay.placeDivergence(OCTOBER_12_2025, DECEMBER_29_2017))
        .map(Differs::kind)
        .hasValue(Kind.PROSPECTIVE);
    var agrees = version(LocalDate.of(2017, 6, 1));
    assertThat(TheTextAndTheLawOnADay.placeDivergence(JUNE_1_2017, agrees)).isEmpty();
    assertThat(TheTextAndTheLawOnADay.placeDivergence(null, JUNE_7_2017)).isEmpty();
  }

  private static ActDate applies(LocalDate day) {
    return new ActDate(
        day,
        ActDate.Kind.APPLICATION,
        false,
        new ActDate.Clause(null, null, List.of(), List.of(), List.of(), ""));
  }

  private static Version version(LocalDate start) {
    return new Version(
        Version.Kind.CONSOLIDATED,
        start,
        "02015R1998-" + start.toString().replace("-", ""),
        false,
        List.of(),
        Set.of(Language.ENG),
        Map.of());
  }
}
