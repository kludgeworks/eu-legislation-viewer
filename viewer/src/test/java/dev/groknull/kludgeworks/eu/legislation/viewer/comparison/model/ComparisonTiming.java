// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Decoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Encoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Times {@link Differ#differences} on two large texts of one act: 02015R1998 of 1 January 2026 and
 * of 1 October 2026. It runs the comparison 5 times to warm up and 15 times measured, and logs the
 * median, the minimum and the maximum in milliseconds on one line.
 *
 * <pre>
 * bazel test //viewer:comparison-timing --test_output=all --cache_test_results=no
 * </pre>
 */
class ComparisonTiming {
  private static final Differ DIFFER = RuleBooks.comparison(Differ.class);

  private static final Logger LOG = LoggerFactory.getLogger(ComparisonTiming.class);

  private static final int WARM_UP = 5;
  private static final int MEASURED = 15;

  @Test
  void timesTheComparisonOfTwoTextsOfOneLargeAct() {
    var earlier = text("06.02.1/02015R1998-20260101.xml");
    var later = text("06.02.1/02015R1998-20261001.xml");

    for (var run = 0; run < WARM_UP; run++) {
      DIFFER.differences(earlier, later);
    }
    var millis = new long[MEASURED];
    var found = false;
    for (var run = 0; run < MEASURED; run++) {
      var start = System.nanoTime();
      var compared = DIFFER.differences(earlier, later);
      millis[run] = (System.nanoTime() - start) / 1_000_000;
      found |= !compared.differences().isEmpty();
    }
    Arrays.sort(millis);

    LOG.info(
        "comparison-timing median_ms={} min_ms={} max_ms={}",
        millis[MEASURED / 2],
        millis[0],
        millis[MEASURED - 1]);
    assertThat(found).as("the comparison has differences").isTrue();
  }

  private static Element text(String path) {
    return Decoder.element(Encoder.encode(LegalTexts.sample(path)));
  }
}
