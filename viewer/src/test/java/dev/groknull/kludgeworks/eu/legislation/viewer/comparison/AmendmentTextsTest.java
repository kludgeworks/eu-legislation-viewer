// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueApis;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.TheChangesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** No sample text shows the first case, in which other acts change the text in between. */
class AmendmentTextsTest {
  private static final TheChangesOfAnAct CHANGES = RuleBooks.comparison(TheChangesOfAnAct.class);

  private static final ActIdentifier SELECTED = new ActIdentifier("32021R0255");
  private static final Version EARLIER = version("2020-07-02");
  private static final Version FIRST = version("2021-03-15", SELECTED);
  private static final Version JULY = version("2021-07-01");
  private static final Version DECEMBER = version("2021-12-31", new ActIdentifier("32019R0103"));
  private static final Version MARCH = version("2022-03-01");

  private static final List<Version> VERSIONS = List.of(EARLIER, FIRST, JULY, DECEMBER, MARCH);

  @Test
  void findsTheLastChangeAcrossChangesOfOtherActs() {
    var withChanges = Set.of(FIRST, JULY, MARCH);
    assertThat(CHANGES.texts(start(), VERSIONS, (from, to) -> withChanges.contains(to)))
        .isEqualTo(new AmendmentTexts(EARLIER, MARCH));
  }

  @Test
  void usesTheFirstTextWhenNoLaterTextHasAChangeOfTheAct() {
    assertThat(CHANGES.texts(start(), List.of(FIRST, JULY, DECEMBER, MARCH), (from, to) -> false))
        .isEqualTo(new AmendmentTexts(EARLIER, FIRST));
  }

  /** Returns the first text of the selected act, in 2015/1998 with only the versions above. */
  private static ActOverTime.AmendmentStart start() {
    var act = RecordedActs.act(new ActIdentifier("32015R1998"));
    var history =
        new Act(
            act.id(),
            act.eli(),
            act.type(),
            act.titles(),
            act.dateOfDocument(),
            act.inForce(),
            act.endOfValidity(),
            act.repealedBy(),
            new Timeline(VERSIONS),
            act.dates(),
            act.amendments(),
            act.publications());
    return Objects.requireNonNull(
        CatalogueApis.histories()
            .versions(
                history, Language.ENG, EARLIER.date(), MARCH.date(), SELECTED.celex(), Map.of())
            .orElseThrow()
            .start());
  }

  private static Version version(String date, ActIdentifier... includes) {
    return new Version(
        Version.Kind.CONSOLIDATED,
        LocalDate.parse(date),
        "02015R1998-" + date.replace("-", ""),
        false,
        List.of(includes),
        Set.of(Language.ENG),
        Map.of());
  }
}
