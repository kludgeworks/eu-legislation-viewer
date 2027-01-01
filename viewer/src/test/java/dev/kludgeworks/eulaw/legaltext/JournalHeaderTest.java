// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.Elements;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Tests the head of the Official Journal page where a published act starts. */
class JournalHeaderTest {
  private static final Map<String, String> OJ_L_299 =
      Map.of("series", "L", "number", "299", "date", "2015-11-14", "page", "1");
  private static final Map<String, String> OJ_L_2024_2181 =
      Map.of("series", "L", "date", "2024-09-06", "page", "1", "document", "2024/2181");

  /** Each row is a publication in the Official Journal, the language of the text and its header. */
  @ParameterizedTest
  @MethodSource("headers")
  void readsTheHeaderOfAPublication(
      Map<String, String> publication, String language, JournalHeader header) {
    assertThat(JournalHeader.of(text("original", publication, language))).isEqualTo(header);
  }

  static Stream<Arguments> headers() {
    var journal = "Official Journal of the European Union";
    return Stream.of(
        arguments(OJ_L_299, "en", new JournalHeader("14.11.2015", "EN", journal, "L 299/1")),
        arguments(
            OJ_L_2024_2181,
            "en",
            new JournalHeader("6.9.2024", "EN", journal, "L series 2024/2181")),
        arguments(
            Map.of("series", "C", "date", "2024-07-17", "page", "1", "document", "2024/4016"),
            "en",
            new JournalHeader("17.7.2024", "EN", journal, "C series C/2024/4016")),
        arguments(
            OJ_L_2024_2181,
            "fr",
            new JournalHeader(
                "6.9.2024", "FR", "Journal officiel de l'Union européenne", "Série L 2024/2181")));
  }

  @Test
  void hasNoHeaderWhenAPartOfThePublicationIsNotKnown() {
    for (var missing : List.of("series", "number", "date", "page")) {
      var publication = new HashMap<>(OJ_L_299);
      publication.remove(missing);

      assertThat(JournalHeader.of(text("original", publication))).as(missing).isNull();
    }
    for (var missing : List.of("series", "date", "document")) {
      var publication = new HashMap<>(OJ_L_2024_2181);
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
    return text(kind, publication, "en");
  }

  private static Element text(String kind, Map<String, String> publication, String language) {
    var source =
        Elements.element(
            "source",
            Map.of(),
            List.of(Elements.element("publication", publication, List.of(), "")),
            "");
    return Elements.element(
        "legalText", Map.of("kind", kind, "xml:lang", language), List.of(source), "");
  }
}
