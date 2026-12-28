// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static java.util.function.Predicate.not;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixturesConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;
import java.util.function.Predicate;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.RestClient;

/**
 * Tests the pages of an act as a reader's browser loads them, on an empty store: the page waits
 * until the act is prepared, then the test follows the address that the page gave. The data is the
 * converter's fixtures: the consolidations of 2015/1998 of 22 March and 1 October 2026, in English.
 * {@code VersionControllerIT} and {@code CompareControllerIT} test the markup of one request.
 */
@Kind.ApplicationIT
@Import({OneActCellar.class, FormexFixturesConfiguration.class})
class CatalogueFlowsApplicationIT {
  private static final String ACT = "/eli/reg_impl/2015/1998/";
  private static final String VERSION = ACT + "2026-03-22/eng";
  private static final String COMPARE = ACT + "eng/compare?from=2026-03-22&to=2026-10-01";
  private static final String EVENTS = ACT + "eng/prepare/events";

  @LocalServerPort int port;
  RestClient http;

  @BeforeEach
  void client() {
    http = RestClient.create("http://localhost:" + port);
  }

  @Test
  void preparesTheActThenBecomesItsPageShowingTheText() {
    var first = page(VERSION);
    // This is the preparing page, unless another test prepared the act first.
    var preparing = first.selectFirst(".preparing");
    if (preparing != null) {
      assertThat(preparing.attr("hx-get")).isEqualTo(VERSION);
      assertThat(preparing.attr("hx-trigger")).isEqualTo("render, done");
      assertThat(preparing.attr("hx-select")).isEqualTo("#page");
      assertThat(
              Objects.requireNonNull(preparing.selectFirst("[hx-sse:connect]"))
                  .attr("hx-sse:connect"))
          .isEqualTo(EVENTS);
      assertThat(preparing.select("h2").eachText()).contains("Preparing this act");
      assertThat(first.select("nav.mode [aria-disabled]")).hasSize(3);
      // Without JavaScript, the page reloads from a meta tag in the head. The tag is never in
      // what a boosted request swaps in.
      assertThat(first.head().html()).contains("<meta http-equiv=\"refresh\" content=\"5\">");
      assertThat(first.select("#page noscript")).isEmpty();
    }

    var arrived =
        until(
            VERSION + "?prepared=true",
            page -> page.selectFirst(".text-column[hx-get^=/content/]") != null);
    // On arrival from the preparing page, the content fades in. There is no receipt.
    assertThat(arrived.select("#page[data-arrived]")).isNotEmpty();
    assertThat(arrived.select(".receipt")).isEmpty();
    assertThat(page(VERSION).select("#page[data-arrived]")).isEmpty();
    var loads = Objects.requireNonNull(arrived.selectFirst(".text-column"));
    assertThat(loads.attr("hx-trigger")).isEqualTo("load");
    // If the text does not arrive, the page shows its failure: Try again, and EUR-Lex.
    assertThat(loads.select("template.failed a"))
        .extracting(Element::text)
        .containsExactly("Try again", "Read it on EUR-Lex ↗ (opens EUR-Lex)");
    assertThat(arrived.select("nav.outline summary a")).isEmpty();
    assertThat(arrived.select("nav.outline > ul > li > a"))
        .extracting(link -> link.attr("href"), Element::text)
        .startsWith(tuple("#art_1", "Article 1"), tuple("#art_2", "Article 2"));

    var article = page(loads.attr("hx-get")).selectFirst("article.legal-text");
    assertThat(article).isNotNull();
    assertThat(article.attr("lang")).isEqualTo("en");
    assertThat(article.select("#art_1 > h2 > .num").text()).isEqualTo("Article 1");
  }

  @Test
  void streamsHowTheActStandsUntilItIsPrepared() throws Exception {
    var request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + EVENTS))
            .header("Accept", "text/event-stream")
            .timeout(Duration.ofMinutes(2))
            .build();
    try (var client = HttpClient.newHttpClient()) {
      var response = client.send(request, HttpResponse.BodyHandlers.ofLines());
      assertThat(response.headers().firstValue("Content-Type"))
          .hasValueSatisfying(type -> assertThat(type).startsWith("text/event-stream"));
      // The stream says how the act stands until it is prepared. It says nothing if another test
      // prepared the act first. Each line of a message is a data line. Then the done event comes.
      var lines = response.body().toList();
      assertThat(lines).contains("event:done");
      var stands =
          String.join(
              "\n",
              lines.subList(0, lines.indexOf("event:done")).stream()
                  .filter(line -> line.startsWith("data:"))
                  .toList());
      if (!stands.isBlank()) {
        assertThat(stands)
            .contains("<hx-partial hx-target=\"#progress\"")
            .containsAnyOf("texts ready", "Waiting its turn");
      }
      assertThat(page(VERSION).selectFirst(".outlined")).isNotNull();
    }
  }

  @Test
  void showsTheTwoDaysAndLoadsTheComparisonIntoItsSlotOnceTheActIsPrepared() {
    var first = page(COMPARE);
    // This is the preparing page, unless another test prepared the act first.
    var preparing = first.selectFirst(".preparing");
    if (preparing != null) {
      assertThat(preparing.attr("hx-get")).isEqualTo(COMPARE);
    }

    var changes = ACT + "eng/compare/differences?from=2026-03-22&to=2026-10-01";
    var page =
        until(
            COMPARE,
            each -> {
              var text = each.getElementById("text");
              return text != null && text.attr("hx-get").equals(changes);
            });
    assertThat(page.select("nav.mode a").eachAttr("href"))
        .containsExactly(ACT + "eng/history?on=2026-10-01", ACT + "2026-10-01/eng");
    assertThat(page.select("#compare-head").text()).isEqualTo("2015/1998 on two days");
    assertThat(page.select("day-picker input[type=date]").eachAttr("value"))
        .containsExactly("2026-03-22", "2026-10-01");
    assertThat(page.select("section.period p").eachText().getFirst())
        .startsWith("From 22 March 2026 to 1 October 2026.")
        .contains("between these days");
    // The page shows days only: no version, no timeline, no act filter.
    assertThat(page.select(".timeline, .reading-card, #acts")).isEmpty();
    var text = Objects.requireNonNull(page.getElementById("text"));
    assertThat(text.attr("hx-trigger")).isEqualTo("load");
    assertThat(text.select(".loading-part")).hasSize(1);

    // The comparison module answers the slot when its comparison is ready.
    var differences =
        await()
            .atMost(Duration.ofMinutes(1))
            .pollDelay(Duration.ZERO)
            .pollInterval(Duration.ofMillis(250))
            .until(
                () ->
                    http.get()
                        .uri(changes)
                        .exchange((asked, answer) ->
                            answer.getStatusCode().is2xxSuccessful()
                                ? new String(
                                    answer.getBody().readAllBytes(), StandardCharsets.UTF_8)
                                : ""),
                not(String::isEmpty));
    assertThat(Jsoup.parse(differences).select("section.difference")).isNotEmpty();
  }

  private Document page(String uri) {
    return Jsoup.parse(Objects.requireNonNull(http.get().uri(uri).retrieve().body(String.class)));
  }

  /** The page at {@code uri} once {@code ready} holds for it. */
  private Document until(String uri, Predicate<Document> ready) {
    return await()
        .atMost(Duration.ofMinutes(1))
        // Poll at once. Otherwise Awaitility first waits an interval, even when the act is already
        // prepared.
        .pollDelay(Duration.ZERO)
        .pollInterval(Duration.ofMillis(250))
        .until(() -> page(uri), ready::test);
  }
}
