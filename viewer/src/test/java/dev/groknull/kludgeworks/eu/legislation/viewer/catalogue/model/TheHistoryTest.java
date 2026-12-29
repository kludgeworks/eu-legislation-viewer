// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import org.junit.jupiter.api.Test;

/** Tests what {@link TheHistory} gives from the answers of its rules, on recorded acts. */
class TheHistoryTest {
  private static final TheHistory HISTORY = CatalogueServices.get(TheHistory.class);

  // Cellar gives the amending directive an entry into force for the whole act, and a day of
  // transposition only for a part.
  @Test
  void givesNoDayAndNoDateOfApplicationForADirectiveWithOnlyItsEntryIntoForce() {
    var act = RecordedActs.act(new ActIdentifier("32013L0036"));

    var dates = HISTORY.wholeActDates(act, new ActIdentifier("32015L2366"));

    assertThat(dates.from()).isNull();
    assertThat(dates.clauses()).isEmpty();
  }
}
