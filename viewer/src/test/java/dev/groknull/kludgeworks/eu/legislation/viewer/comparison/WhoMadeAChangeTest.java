// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment.Role;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Tests which acts can have changed an occurrence while the law had it ({@link
 * WhoMadeAChange#actChangesOnlyWhatTheLawHas}), and the amendments that {@link
 * Attribution#amendmentsOf} keeps.
 */
class WhoMadeAChangeTest {
  private static final LocalDate FIRST_INCLUDED = LocalDate.of(2019, 2, 1);

  @Test
  void aDeletionOfTheKeptProvisionDoesNotChangeTheLiveProvisionAtItsNumber() {
    assertThat(rule(Kind.CHANGED, true, true)).isFalse();
  }

  @Test
  void aChangeOfTheSameActAroundTheOccurrenceStillCounts() {
    assertThat(rule(Kind.CHANGED, false, true)).isTrue();
  }

  @Test
  void anActThatDidNotDeleteTheKeptProvisionStillCounts() {
    assertThat(rule(Kind.CHANGED, true, false)).isTrue();
  }

  @Test
  void theDeletedOccurrenceTakesItsDeletion() {
    assertThat(rule(Kind.DELETED, true, true)).isTrue();
  }

  @Test
  void anActThatATagNamesAfterTheRemovalDidNotChangeTheOccurrence() {
    assertThat(
            WhoMadeAChange.actChangesOnlyWhatTheLawHas(
                new WhoMadeAChange.NamedBy.Tagged(),
                FIRST_INCLUDED,
                List.of(FIRST_INCLUDED.minusDays(1)),
                Kind.DELETED))
        .isFalse();
  }

  @Test
  void anActThatATagNamesIsNotCheckedAgainstTheInsertionOfTheLiveProvision() {
    var cellar =
        new WhoMadeAChange.NamedBy.Cellar(true, List.of(FIRST_INCLUDED.plusDays(1)), false, false);

    assertThat(
            WhoMadeAChange.actChangesOnlyWhatTheLawHas(
                cellar, FIRST_INCLUDED, List.of(), Kind.INSERTED))
        .isFalse();
    assertThat(
            WhoMadeAChange.actChangesOnlyWhatTheLawHas(
                new WhoMadeAChange.NamedBy.Tagged(), FIRST_INCLUDED, List.of(), Kind.INSERTED))
        .isTrue();
  }

  @Test
  void cellarsDeletionOfTheKeptProvisionIsNotAChangeOfTheLiveProvisionReplacedWhole() {
    var deleter = new ActIdentifier("32016R0841");
    var inserter = new ActIdentifier("32017R0330");
    var replacer = new ActIdentifier("32017R1501");
    var eId = "art_11c";
    var deletion = amendment(deleter, Role.DELETION);
    var insertion = amendment(inserter, Role.ADDITION);
    var replacement = amendment(replacer, Role.REPLACEMENT);
    var amended = new Amended(Map.of(eId, List.of(deletion, insertion, replacement)), 0);
    var later =
        new TextTags(
            List.of(eId),
            Set.of(eId),
            Map.of(replacer, Set.of(eId)),
            Map.of(deleter, Set.of(eId)),
            Set.of(deleter, replacer),
            Map.of(),
            Map.of(),
            Set.of());
    var act = RecordedActs.act(new ActIdentifier("32015R1998"));
    var versions = act.timeline().versions();

    var result =
        Attribution.amendmentsOf(
            amended,
            difference(eId),
            later,
            new Inclusions(
                act.timeline(),
                Map.of(
                    versions.get(1),
                    List.of(deleter),
                    versions.get(2),
                    List.of(inserter),
                    versions.get(3),
                    List.of(replacer))),
            first(versions),
            versions.getLast());

    assertThat(result).containsExactly(insertion, replacement);
  }

  private static Version first(List<Version> versions) {
    return versions.getFirst();
  }

  private static boolean rule(Kind kind, boolean atTheNumber, boolean deletedTheKeptProvision) {
    return WhoMadeAChange.actChangesOnlyWhatTheLawHas(
        new WhoMadeAChange.NamedBy.Cellar(true, List.of(), atTheNumber, deletedTheKeptProvision),
        FIRST_INCLUDED,
        List.of(),
        kind);
  }

  private static Amendment amendment(ActIdentifier act, Role role) {
    return new Amendment(
        act, new Location("AR 11c"), new Place("Article 11c"), role, null, null, Set.of());
  }

  private static Difference difference(String eId) {
    return new Difference(
        eId,
        Kind.CHANGED,
        new Sibling(eId, "article", ""),
        new Element("occurrence", Map.of("eId", eId), List.of(), ""),
        0,
        0,
        Difference.Where.outermost(),
        Difference.Before.nothing(),
        Difference.Tags.none(),
        null,
        List.of());
  }
}
