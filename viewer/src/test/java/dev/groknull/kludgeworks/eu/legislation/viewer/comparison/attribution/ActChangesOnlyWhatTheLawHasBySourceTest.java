// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment.Role;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Tests which acts can have changed an occurrence while the law had it ({@link
 * WhoMadeAChange.ActChangesOnlyWhatTheLawHas}), by the source that names the act.
 */
class ActChangesOnlyWhatTheLawHasBySourceTest {
  private static final LocalDate FIRST_INCLUDED = LocalDate.of(2019, 2, 1);

  @Test
  void aChangeOfTheSameActAroundTheOccurrenceStillCounts() {
    assertThat(rule(Kind.CHANGED, false, true)).isTrue();
  }

  @Test
  void anActThatATagNamesIsNotCheckedAgainstTheInsertionOfTheLiveProvision() {
    var cellar =
        new WhoMadeAChange.NamedBy.Cellar(
            Role.ADDITION, true, List.of(FIRST_INCLUDED.plusDays(1)), false, false);

    assertThat(law(cellar, FIRST_INCLUDED, List.of(), Kind.INSERTED)).isFalse();
    assertThat(law(new WhoMadeAChange.NamedBy.Tagged(), FIRST_INCLUDED, List.of(), Kind.INSERTED))
        .isTrue();
  }

  private static boolean rule(Kind kind, boolean atTheNumber, boolean deletedTheKeptProvision) {
    return law(
        new WhoMadeAChange.NamedBy.Cellar(
            Role.DELETION, true, List.of(), atTheNumber, deletedTheKeptProvision),
        FIRST_INCLUDED,
        List.of(),
        kind);
  }

  private static boolean law(
      WhoMadeAChange.NamedBy namedBy,
      LocalDate firstIncluded,
      List<LocalDate> removalsFirstIncluded,
      Kind kind) {
    var removals = new ArrayList<Amendment>();
    var firstIncludedOf = new HashMap<ActIdentifier, LocalDate>();
    for (var i = 0; i < removalsFirstIncluded.size(); i++) {
      var remover = new ActIdentifier("3201" + i + "R0001");
      removals.add(amendment(remover, Role.DELETION));
      firstIncludedOf.put(remover, removalsFirstIncluded.get(i));
    }
    return new WhoMadeAChange.ActChangesOnlyWhatTheLawHas(
            namedBy, firstIncluded, removals, firstIncludedOf, kind)
        .answer();
  }

  private static Amendment amendment(ActIdentifier act, Role role) {
    return new Amendment(
        act, new Location("AR 11c"), new Place("Article 11c"), role, null, null, Set.of());
  }
}
