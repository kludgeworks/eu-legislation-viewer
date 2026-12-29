// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment.Role;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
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
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Tests the amendments that {@link WhoMadeIt#amendmentsOf} keeps, and who it says made a change.
 */
class WhoMadeItTest {
  private static final WhoMadeIt WHO = ComparisonServices.get(WhoMadeIt.class);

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
    var amended = new Amended(Map.of(eId, atTheNumber), 0, Map.of());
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
            difference.tags(),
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
}
