// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests the acts of a change of the page of an act. The difference is real (2015/1998, texts of 1
 * January 2026 and 1 October 2026); the acts that made it and their days are constructed.
 */
class ActPageTest {
  private static final Element EARLIER = LegalTexts.stored("02015R1998-20260101");
  private static final Element LATER = LegalTexts.stored("02015R1998-20261001");
  private static final ActPage.Reference FEBRUARY_2026 = reference("32026R0449", "2026/449");
  private static final ActPage.Reference FEBRUARY_2021 = reference("32021R0255", "2021/255");
  private static final ActPage.Reference EVENT = reference("32019R0413", "2019/413");
  private static final LocalDate OCTOBER = LocalDate.parse("2026-10-01");

  @Test
  void namesTheActsOfAChangeAndTheDaysThatAreNotTheDayOfTheAct() {
    var difference =
        ComparisonServices.get(Differ.class)
            .differences(
                EARLIER, LegalTexts.tagging(EARLIER), LATER, LegalTexts.tagging(LATER), Set.of())
            .differences()
            .getFirst();
    var made =
        change(
            difference,
            List.of(by(FEBRUARY_2026, OCTOBER), by(FEBRUARY_2026, OCTOBER), by(EVENT, null)),
            List.of());
    var possible = change(difference, List.of(), List.of(by(FEBRUARY_2021, null), by(EVENT, null)));

    assertThat(made.acts()).containsExactly(FEBRUARY_2026, EVENT);
    assertThat(made.possibleActs()).isEmpty();
    assertThat(made.differentDays()).containsExactly(OCTOBER);
    assertThat(possible.acts()).isEmpty();
    assertThat(possible.possibleActs()).containsExactly(FEBRUARY_2021, EVENT);
    assertThat(possible.differentDays()).isEmpty();
  }

  private static ActPage.Change change(
      Difference difference, List<ActPage.ByAct> madeBy, List<ActPage.ByAct> oneOf) {
    return new ActPage.Change(difference, madeBy, oneOf, null, Modification.AMENDED, true);
  }

  private static ActPage.ByAct by(ActPage.Reference act, @Nullable LocalDate day) {
    return new ActPage.ByAct(
        act,
        Modification.REPLACED,
        null,
        day == null ? null : new Applying.From(day, false, List.of()));
  }

  private static ActPage.Reference reference(String celex, String cited) {
    return new ActPage.Reference(
        new ActIdentifier(celex), cited, URI.create("https://eur-lex.europa.eu/" + celex));
  }
}
