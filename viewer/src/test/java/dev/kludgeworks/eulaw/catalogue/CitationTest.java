// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Tests how a typed citation is read ({@link Citation#read}). */
class CitationTest {
  @Test
  void readsWhatACitationHas() {
    assertThat(Citation.read("Implementing Regulation (EU) No 2015/1998"))
        .hasValue(
            new Citation(
                "2015", "1998", CelexType.REGULATION, Citation.Subtype.IMPL, true, "EU", ""));
    assertThat(Citation.read("2010/185/CFSP"))
        .hasValue(new Citation("2010", "185", null, null, false, "", "CFSP"));
    assertThat(Citation.read("Regulation (EC) No 2531/98").map(Citation::numbers))
        .hasValue("2531/98");
  }

  @Test
  void isNoCitationWithoutTwoNumbers() {
    assertThat(Citation.read("GDPR")).isEmpty();
    assertThat(Citation.read("2015/1998 aviation")).isEmpty();
  }
}
