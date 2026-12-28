// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixturesConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.TestcontainersConfiguration;
import java.time.Duration;
import java.util.Objects;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.RestClient;

/**
 * Tests what the compare page shows in place of the changes, on the whole application, once the act
 * is prepared. The data is the converter's fixtures: the consolidations of 2015/1998 of 22 March
 * and 1 October 2026, in English. {@code CatalogueFlowsApplicationIT} tests the preparation and the
 * slot, and {@code CompareControllerIT} the markup of one request.
 */
// Bind to 127.0.0.1, where the test client calls. On the wildcard address, the port that the
// system picks can be one that another program, such as an IDE, holds on 127.0.0.1.
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "server.address=127.0.0.1")
@Import({TestcontainersConfiguration.class, OneActCellar.class, FormexFixturesConfiguration.class})
class ComparePagesIT {
  private static final String ACT = "/eli/reg_impl/2015/1998/";
  private static final String PAGE = ACT + "eng/compare?from=2026-03-22&to=2026-10-01";

  @LocalServerPort int port;
  RestClient http;

  @BeforeEach
  void client() {
    http = RestClient.create("http://localhost:" + port);
  }

  @Test
  void saysWhyAVersionCantBeComparedInPlaceOfTheChanges() {
    prepared(PAGE, ACT + "eng/compare/differences?from=2026-03-22&to=2026-10-01");

    // From the original. The fixtures have no Formex of it.
    var page = get(ACT + "eng/compare?from=2015-11-30&to=2021-03-15");

    assertThat(page.select("#text .failure-panel h2").text()).isEqualTo("Not available in English");
  }

  @Test
  void saysThatTheWordingIsTheSameWhereTheTwoDaysHaveOneText() {
    prepared(PAGE, ACT + "eng/compare/differences?from=2026-03-22&to=2026-10-01");

    var same = get(ACT + "eng/compare?from=2026-10-01&to=2026-10-09");
    assertThat(same.select(".same-version p").eachText())
        .first()
        .isEqualTo("The wording is the same on the two days.");
    assertThat(same.select(".same-version a").eachAttr("href"))
        .containsExactly(ACT + "2026-10-09/eng");
    assertThat(same.select("section.period p").eachText().getFirst())
        .contains("No amending act changed 2015/1998 between these days.");
  }

  private Document get(String uri) {
    return Jsoup.parse(Objects.requireNonNull(http.get().uri(uri).retrieve().body(String.class)));
  }

  /**
   * The page at {@code uri} when the act is prepared: its changes slot loads from {@code changes}.
   */
  private Document prepared(String uri, String changes) {
    return await()
        .atMost(Duration.ofMinutes(1))
        // Poll at once. Otherwise Awaitility first waits an interval, even when the act is already
        // prepared.
        .pollDelay(Duration.ZERO)
        .pollInterval(Duration.ofMillis(250))
        .until(
            () -> get(uri),
            page -> {
              var text = page.getElementById("text");
              return text != null && text.attr("hx-get").equals(changes);
            });
  }
}
