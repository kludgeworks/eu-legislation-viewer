// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.attribution;

import static org.assertj.core.api.Assertions.assertThat;

import dev.kludgeworks.eulaw.catalogue.ActIdentifier;
import dev.kludgeworks.eulaw.catalogue.Amended;
import dev.kludgeworks.eulaw.catalogue.Amendment;
import dev.kludgeworks.eulaw.catalogue.Amendment.Role;
import dev.kludgeworks.eulaw.catalogue.Inclusions;
import dev.kludgeworks.eulaw.catalogue.TextTags;
import dev.kludgeworks.eulaw.catalogue.Version;
import dev.kludgeworks.eulaw.catalogue.infra.RecordedActs;
import dev.kludgeworks.eulaw.comparison.Attribution;
import dev.kludgeworks.eulaw.comparison.ComparisonServices;
import dev.kludgeworks.eulaw.comparison.Difference;
import dev.kludgeworks.eulaw.comparison.Difference.Kind;
import dev.kludgeworks.eulaw.comparison.Difference.Sibling;
import dev.kludgeworks.eulaw.content.AttributeValues.OccurrenceKind;
import dev.kludgeworks.eulaw.content.Elements;
import dev.kludgeworks.eulaw.content.Modification;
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
                each -> each.act().equals(amendingAct) && "AR 10".equals(each.location().code()))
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
        new Sibling(eId, OccurrenceKind.ARTICLE, ""),
        Elements.element("occurrence", Map.of("eId", eId), List.of(), ""),
        0,
        0,
        Difference.Where.outermost(),
        Difference.Before.nothing(),
        Difference.Tags.none(),
        null,
        List.of());
  }
}
