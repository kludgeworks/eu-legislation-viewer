// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixturesConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.time.Duration;
import java.util.Objects;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.RestClient;

/**
 * Tests the page of an act as a reader's browser loads it, on an empty store: the page waits until
 * the texts are prepared, then shows the text with its changes. The act is 2015/1998 after
 * 2026/449, from the recorded answers of Cellar and the converter's fixtures of its texts of 2026.
 */
@Kind.ApplicationIT
@Import({RecordedCellar.class, FormexFixturesConfiguration.class})
class TheActApplicationIT {
  private static final String PAGE = "/eli/reg_impl/2015/1998/eng/after/32026R0449";

  @LocalServerPort int port;

  @Test
  void showsTheTextAfter2026Slash449WithItsChangesOnceItsTextsArePrepared() {
    var http = RestClient.create("http://127.0.0.1:" + port);

    var page =
        await()
            .atMost(Duration.ofMinutes(3))
            .pollInterval(Duration.ofSeconds(1))
            .ignoreExceptions()
            .until(() -> get(http), html -> html.select(".preparing").isEmpty());

    assertThat(page.select("h1.title").text()).isNotBlank();
    assertThat(page.select(".which .selected").text())
        .isEqualTo("After 2026/449. Applies from 22 March 2026.");
    assertThat(page.select(".which a.count").text()).isEqualTo("71 changes");
    assertThat(page.select("a.act-sign")).hasSize(71);
    assertThat(page.select("[id]").eachAttr("id")).doesNotHaveDuplicates();
  }

  private static Document get(RestClient http) {
    return Jsoup.parse(Objects.requireNonNull(http.get().uri(PAGE).retrieve().body(String.class)));
  }
}
