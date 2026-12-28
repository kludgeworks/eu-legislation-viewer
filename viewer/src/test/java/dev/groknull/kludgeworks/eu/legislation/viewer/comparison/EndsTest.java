// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueApis;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.Asking;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.TheChangesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Failure;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The two texts of a comparison of 2015/1998 limited to one act, when a text after the first text
 * of the act is not built. The later text, the last text, is built.
 */
class EndsTest {
  @ParameterizedTest(name = "{0}")
  @MethodSource("notBuilt")
  void aTextAfterTheFirstTextOfTheActThatIsNotBuiltGivesTheEnds(
      String state, Text fourth, Class<? extends Ends.TwoTexts> ends) {
    assertThat(texts(fourth)).isInstanceOf(ends);
  }

  static Stream<Arguments> notBuilt() {
    return Stream.of(
        arguments(
            "failed: the comparison fails",
            new Text.Failed(Failure.UNAVAILABLE, null),
            Ends.Failed.class),
        arguments("not settled: not built yet", new Text.Waiting(0), Ends.NotBuiltYet.class));
  }

  /** Compares the second and third versions, limited to an act that the third includes first. */
  private static Ends.TwoTexts texts(Text fourth) {
    var act = RecordedActs.act(new ActIdentifier("32015R1998"));
    var all = Asking.versions(act);
    var texts = new LinkedHashMap<Version, Text>();
    for (var i = 0; i < all.size(); i++) {
      texts.put(all.get(i), i == 3 ? fourth : new Text.Ready(new TextId(i)));
    }
    var only = Asking.between(Inclusions.listed(act.timeline()), all.get(1), all.get(2)).getFirst();
    var started = Instant.parse("2026-12-15T08:00:00Z");
    var compared =
        CatalogueApis.histories()
            .versions(
                act, Language.ENG, all.get(1).date(), all.get(2).date(), only.celex(), Map.of())
            .orElseThrow();
    return ComparisonServices.get(TheChangesOfAnAct.class)
        .ends(
            act,
            Language.ENG,
            compared,
            new Preparation(act.id(), Language.ENG, started, null, texts, List.of(), 0),
            (versions, selected, start, through) -> new AmendmentTexts(start.earlier(), through))
        .texts();
  }
}
