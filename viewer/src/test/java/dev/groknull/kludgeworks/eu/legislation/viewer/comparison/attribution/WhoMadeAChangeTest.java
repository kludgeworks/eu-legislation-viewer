// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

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
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Tests which acts can have changed an occurrence while the law had it ({@link
 * WhoMadeAChange.ActChangesOnlyWhatTheLawHas}), and the amendments that {@link
 * WhoMadeIt#amendmentsOf} keeps.
 */
class WhoMadeAChangeTest {
  private static final WhoMadeIt WHO = ComparisonServices.get(WhoMadeIt.class);
  private static final WhoMadeAChange.ActChangesOnlyWhatTheLawHas WHILE_THE_LAW_HAS_IT =
      ComparisonServices.get(WhoMadeAChange.ActChangesOnlyWhatTheLawHas.class);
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
            law(
                new WhoMadeAChange.NamedBy.Tagged(),
                FIRST_INCLUDED,
                List.of(FIRST_INCLUDED.minusDays(1)),
                Kind.DELETED))
        .isFalse();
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
        WHO.amendmentsOf(
            amended,
            difference(eId, Kind.CHANGED),
            later,
            new Inclusions(
                act.timeline(),
                Map.of(
                    versions.get(1),
                    withTagged(versions.get(1), deleter),
                    versions.get(2),
                    withTagged(versions.get(2), inserter),
                    versions.get(3),
                    withTagged(versions.get(3), replacer))),
            versions.getFirst(),
            versions.getLast());

    assertThat(result).containsExactly(insertion, replacement);
  }

  @Test
  void cellarNamesTheInsertionByTheActThatAlsoDeletedTheKeptProvision() {
    var act = RecordedActs.act(new ActIdentifier("31993R0752"));
    var amendingAct = new ActIdentifier("31998R1526");
    var eId = "art_10";
    var atTheNumber =
        act.amendments().stream()
            .filter(
                each -> each.act().equals(amendingAct) && each.location().code().equals("AR 10"))
            .toList();
    assertThat(atTheNumber)
        .extracting(Amendment::role)
        .containsExactlyInAnyOrder(Role.ADDITION, Role.DELETION);
    var amended = new Amended(Map.of(eId, atTheNumber), 0);
    var later =
        new TextTags(
            List.of(eId, eId),
            Set.of(eId),
            Map.of(),
            Map.of(amendingAct, Set.of(eId)),
            Set.of(amendingAct),
            Map.of(),
            Map.of(),
            Set.of());
    var timeline = act.timeline();
    var from = version(timeline.versions(), "01993R0752-19930401");
    var firstIncluded = version(timeline.versions(), "01993R0752-19980901");
    var to = version(timeline.versions(), "01993R0752-20040701");
    var included = Inclusions.listed(timeline);
    var difference = difference(eId, Kind.INSERTED);

    var amendments = WHO.amendmentsOf(amended, difference, later, included, from, to);

    assertThat(amendments).extracting(Amendment::role).containsExactly(Role.ADDITION);
    var attribution =
        WHO.of(
            act,
            included,
            from,
            to,
            Asking.between(included, from, to),
            difference.kind(),
            List.of(),
            amendments,
            List.of());
    assertThat(attribution.steps())
        .containsExactly(
            new Attribution.Step(
                firstIncluded, List.of(amendingAct), Modification.INSERTED, Set.of()));
  }

  private static Version version(List<Version> versions, String celex) {
    return versions.stream().filter(each -> each.celex().equals(celex)).findFirst().orElseThrow();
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
    return WHILE_THE_LAW_HAS_IT.answer(
        new WhoMadeAChange.ActChangesOnlyWhatTheLawHas.Facts(
            namedBy, firstIncluded, removals, firstIncludedOf, kind));
  }

  private static Amendment amendment(ActIdentifier act, Role role) {
    return new Amendment(
        act, new Location("AR 11c"), new Place("Article 11c"), role, null, null, Set.of());
  }

  private static Difference difference(String eId, Kind kind) {
    return new Difference(
        eId,
        kind,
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

  /** Returns Cellar's list for {@code version}, then {@code tagged}. */
  private static List<ActIdentifier> withTagged(Version version, ActIdentifier tagged) {
    return Stream.concat(version.integrates().stream(), Stream.of(tagged)).toList();
  }
}
