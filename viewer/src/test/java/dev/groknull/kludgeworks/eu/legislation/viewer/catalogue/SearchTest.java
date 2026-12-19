// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches.Query;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class SearchTest {
  @Test
  void takesTheWordsOfWhatAReaderTypedInLowerCase() {
    assertThat(Query.of("  Aviation-security, ‘air cargo’ 2015/1998 ", Kind.ALL, 0, 20))
        .map(Query::words)
        .hasValue(List.of("aviation", "security", "air", "cargo", "2015", "1998"));
  }

  @Test
  void takesTheFirstTenWordsOnly() {
    var words = String.join(" ", Collections.nCopies(12, "security"));

    assertThat(Query.of(words, Kind.ALL, 0, 20).orElseThrow().words()).hasSize(Query.MOST_WORDS);
  }

  @Test
  void isNoSearchWithoutWords() {
    assertThat(Query.of(" – / ", Kind.ALL, 0, 20)).isEmpty();
  }

  @Test
  void hasAKindByItsCode() {
    assertThat(Kind.of("amending")).hasValue(Kind.AMENDING);
    assertThat(Kind.of("treaty")).isEmpty();
  }

  @Test
  void readsWhatACitationHas() {
    assertThat(Citation.read("Implementing Regulation (EU) No 2015/1998"))
        .hasValue(new Citation("2015", "1998", "R", "IMPL", true, "EU", ""));
    assertThat(Citation.read("2010/185/CFSP"))
        .hasValue(new Citation("2010", "185", "", "", false, "", "CFSP"));
    assertThat(Citation.read("Regulation (EC) No 2531/98").map(Citation::numbers))
        .hasValue("2531/98");
  }

  @Test
  void isNoCitationWithoutTwoNumbers() {
    assertThat(Citation.read("GDPR")).isEmpty();
    assertThat(Citation.read("2015/1998 aviation")).isEmpty();
  }
}
