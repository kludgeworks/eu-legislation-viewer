// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import static java.util.function.Predicate.not;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixturesConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.RestClient;

/**
 * Tests the comparison's fragments of the compare page as a reader's browser loads them, on an
 * empty store: the test opens the page until the act is prepared, then loads the fragments from the
 * addresses that the page gave. The data is the converter's fixtures: the consolidations of
 * 2015/1998 of 22 March and 1 October 2026, in English. {@code ComparisonViewsControllerIT} and
 * {@code DifferenceControllerIT} test the markup of one request.
 */
@Kind.ApplicationIT
@Import({OneActCellar.class, FormexFixturesConfiguration.class})
class ComparisonFlowsApplicationIT {
  private static final String ACT = "/eli/reg_impl/2015/1998/";
  private static final String PAGE = ACT + "eng/compare?from=2026-03-22&to=2026-10-01";
  private static final String DIFFERENCES =
      ACT + "eng/compare/differences?from=2026-03-22&to=2026-10-01";

  @LocalServerPort int port;
  RestClient http;

  @BeforeEach
  void client() {
    http = RestClient.create("http://localhost:" + port);
  }

  @Test
  void comparesTheVersionsOnceTheActIsPrepared() {
    var differences = prepared();
    assertThat(differences.select("section.difference").eachAttr("id"))
        .containsExactly(
            "difference-1",
            "difference-2",
            "difference-3",
            "difference-4",
            "difference-5",
            "difference-6");
  }

  @Test
  void opensAFoldWithItsOccurrencesFromTheText() {
    var differences = prepared();
    var fold =
        Objects.requireNonNull(
            differences.selectFirst("details.fold:contains(Points (a) and (b))"));
    // The content module serves the occurrences, not the comparison module.
    var occurrences =
        Jsoup.parse(
            Objects.requireNonNull(
                http.get().uri(URI.create(fold.attr("hx-get"))).retrieve().body(String.class)));
    assertThat(occurrences.select("div.occurrence").eachAttr("id"))
        .containsExactly("anx/pnt_8.1.2.3/pnt_a", "anx/pnt_8.1.2.3/pnt_b");
  }

  private Document get(String uri) {
    return Jsoup.parse(Objects.requireNonNull(http.get().uri(uri).retrieve().body(String.class)));
  }

  /**
   * The differences, once the act is prepared. Opening the compare page prepares the act, once the
   * catalogue has it: until then, the page waits for the lookup of the act, and asks again when it
   * ends, as this does. Until both texts are built, the differences are not found.
   */
  private Document prepared() {
    await()
        .atMost(Duration.ofMinutes(1))
        .pollDelay(Duration.ZERO)
        .pollInterval(Duration.ofMillis(250))
        .until(() -> get(PAGE).getElementById("act-lookup") == null);
    var body =
        await()
            .atMost(Duration.ofMinutes(1))
            // Poll at once. Otherwise Awaitility first waits an interval, even when the act is
            // already prepared.
            .pollDelay(Duration.ZERO)
            .pollInterval(Duration.ofMillis(250))
            .until(
                () ->
                    http.get()
                        .uri(DIFFERENCES)
                        .exchange((request, response) ->
                            response.getStatusCode().is2xxSuccessful()
                                ? new String(
                                    response.getBody().readAllBytes(), StandardCharsets.UTF_8)
                                : ""),
                not(String::isEmpty));
    return Jsoup.parse(body);
  }
}
