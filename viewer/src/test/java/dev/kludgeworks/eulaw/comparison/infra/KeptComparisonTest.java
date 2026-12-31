// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.infra;

import static org.assertj.core.api.Assertions.assertThat;

import dev.kludgeworks.eulaw.comparison.Comparison;
import dev.kludgeworks.eulaw.comparison.ComparisonServices;
import dev.kludgeworks.eulaw.comparison.Difference;
import dev.kludgeworks.eulaw.comparison.infra.ValkeyComparisonStore.Kept;
import dev.kludgeworks.eulaw.comparison.model.Comparing;
import dev.kludgeworks.eulaw.comparison.model.Differ;
import dev.kludgeworks.eulaw.content.TextId;
import dev.kludgeworks.eulaw.content.model.LegalTexts;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests that a comparison reads back from the JSON that Valkey keeps. The store takes an entry that
 * it cannot read as an entry that it does not have, so nothing else fails when this breaks: the
 * viewer only makes each comparison again.
 */
class KeptComparisonTest {
  private static final TextId FROM = new TextId(1);
  private static final TextId TO = new TextId(2);

  @ParameterizedTest
  @CsvSource({
    "02015R1998-20260322, 02015R1998-20261001",
    "02018R2019-20250220, 02018R2019-20250623",
    "02017G0119-20220128, 02017G0119-20260429"
  })
  void readsBackWhatItKeeps(String from, String to) {
    var json = JsonMapper.shared();
    var compared =
        Comparing.differences(
            ComparisonServices.get(Differ.class), LegalTexts.stored(from), LegalTexts.stored(to));
    var comparison =
        new Comparison(
            FROM,
            TO,
            compared.differences().stream().map(Difference::kept).toList(),
            compared.closing(),
            compared.withoutPreamble());

    var written = json.writeValueAsBytes(Kept.of(comparison));
    var kept = json.readValue(written, Kept.class);

    assertThat(comparison.differences()).isNotEmpty();
    assertThat(kept.comparison(FROM, TO)).isEqualTo(comparison);
  }
}
