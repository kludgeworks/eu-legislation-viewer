// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Tests the head of the Official Journal page where a published act starts. */
class JournalHeaderTest {
  private static final Map<String, String> OJ_L_299 =
      Map.of("series", "L", "number", "299", "date", "2015-11-14", "page", "1");

  @Test
  void readsTheHeaderOfAnOriginalAct() {
    assertThat(JournalHeader.of(text("original", OJ_L_299)))
        .isEqualTo(
            new JournalHeader(
                "14.11.2015", "EN", "Official Journal of the European Union", "L 299/1"));
  }

  @Test
  void hasNoHeaderWhenAPartOfThePublicationIsNotKnown() {
    for (var missing : List.of("series", "number", "date", "page")) {
      var publication = new HashMap<>(OJ_L_299);
      publication.remove(missing);

      assertThat(JournalHeader.of(text("original", publication))).as(missing).isNull();
    }
  }

  @Test
  void hasNoHeaderForAConsolidatedVersionOrAnActBeforeFebruary2003() {
    var before = new HashMap<>(OJ_L_299);
    before.put("date", "2003-01-31");

    assertThat(JournalHeader.of(text("consolidated", OJ_L_299))).isNull();
    assertThat(JournalHeader.of(text("original", before))).isNull();
  }

  private static Element text(String kind, Map<String, String> publication) {
    var source =
        new Element(
            "source",
            Map.of(),
            List.of(new Element("publication", publication, List.of(), "")),
            "");
    return new Element("legal-text", Map.of("kind", kind, "xml:lang", "en"), List.of(source), "");
  }
}
