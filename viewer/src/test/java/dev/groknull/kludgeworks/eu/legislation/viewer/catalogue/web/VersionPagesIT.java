// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixturesConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.TestcontainersConfiguration;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Objects;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.web.client.RestClient;

/**
 * Tests what a version page shows in place of its text, on the whole application, once the act is
 * prepared. The data is the converter's fixtures, with the consolidation of 2015/1998 of 22 March
 * 2026 in English. Today is 1 June 2021. {@code CatalogueFlowsApplicationIT} tests the preparation
 * and the text, and {@code VersionControllerIT} the markup of one request.
 */
// Bind to 127.0.0.1, where the test client calls. On the wildcard address, the port that the
// system picks can be one that another program, such as an IDE, holds on 127.0.0.1.
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "server.address=127.0.0.1")
@Import({TestcontainersConfiguration.class, OneActCellar.class, FormexFixturesConfiguration.class})
class VersionPagesIT {
  private static final String PAGE = "/eli/reg_impl/2015/1998/2026-03-22/eng";

  @LocalServerPort int port;
  RestClient http;

  @BeforeEach
  void client() {
    http = RestClient.create("http://localhost:" + port);
  }

  @Test
  void saysWhyAVersionsTextCouldntBeMadeInItsPlaceWithWhatCanHelp() {
    prepared();

    // The original. The fixtures have no Formex of it.
    var page = page("/eli/reg_impl/2015/1998/2015-11-30/eng");

    var failure = Objects.requireNonNull(page.selectFirst("#text .failure-panel"));
    assertThat(failure.select("h2").text()).isEqualTo("Not available in English");
    // A retry cannot help, so there is no retry form.
    assertThat(failure.select("form")).isEmpty();
    assertThat(failure.select(".failure-panel .choices a"))
        .extracting(link -> link.attr("href"), Element::text)
        .startsWith(
            tuple("/eli/reg_impl/2015/1998/2015-11-30/fra", "Read it in French"),
            tuple(
                "/eli/reg_impl/2015/1998/2021-03-15/eng",
                "Read the text after (from 15 March 2021)"));
  }

  private Document page(String uri) {
    return Jsoup.parse(Objects.requireNonNull(http.get().uri(uri).retrieve().body(String.class)));
  }

  /** Waits until the act is prepared and its page shows the text. */
  private void prepared() {
    await()
        .atMost(Duration.ofMinutes(1))
        // Poll at once. Otherwise Awaitility first waits an interval, even when the act is already
        // prepared.
        .pollDelay(Duration.ZERO)
        .pollInterval(Duration.ofMillis(250))
        .until(() -> page(PAGE), page -> page.getElementById("text") != null);
  }

  /**
   * Sets today for the pages to 1 June 2021. On that day the consolidation of 15 March 2021
   * applies.
   */
  @TestConfiguration(proxyBeanMethods = false)
  static class OnTheFirstOfJune2021 {
    @Bean
    @Primary
    @SuppressWarnings("TimeZoneUsage") // a fixed stand-in for the app's Clock bean
    Clock firstOfJune2021() {
      return Clock.fixed(Instant.parse("2021-06-01T08:00:00Z"), ZoneOffset.UTC);
    }
  }
}
