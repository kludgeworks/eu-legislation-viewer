// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.kludgeworks.eulaw.catalogue.ActIdentifier;
import dev.kludgeworks.eulaw.catalogue.Inclusions;
import dev.kludgeworks.eulaw.catalogue.Preparation;
import dev.kludgeworks.eulaw.catalogue.Text;
import dev.kludgeworks.eulaw.catalogue.Version;
import dev.kludgeworks.eulaw.catalogue.application.CatalogueApis;
import dev.kludgeworks.eulaw.catalogue.infra.RecordedActs;
import dev.kludgeworks.eulaw.comparison.attribution.Asking;
import dev.kludgeworks.eulaw.comparison.attribution.TheChangesOfAnAct;
import dev.kludgeworks.eulaw.content.TextId;
import dev.kludgeworks.eulaw.ingest.Failure;
import dev.kludgeworks.eulaw.language.Language;
import java.time.Instant;
import java.util.LinkedHashMap;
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
            new Text.Failed(Failure.UNAVAILABLE),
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
            new Preparation(act.id(), Language.ENG, started, null, texts, 0),
            (versions, selected, start, through) -> new AmendmentTexts(start.earlier(), through))
        .texts();
  }
}
