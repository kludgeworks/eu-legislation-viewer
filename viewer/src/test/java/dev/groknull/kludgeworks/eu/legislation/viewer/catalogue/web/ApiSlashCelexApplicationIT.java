// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.ActSource;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixturesConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.TestcontainersConfiguration;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests the links of an act whose CELEX number has a {@code /}, as a client gets them from Tomcat,
 * which gives the {@code /} as {@code %2F} in the address. A test with {@code @WebMvcTest} cannot
 * show this: its request has no Tomcat, which gives the servlet path that the links are built from.
 * The act is 2015/1998 of the recorded Cellar with the CELEX number C/2025/03118 of the OJ C
 * series, and its texts are the converter's fixtures.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "server.address=127.0.0.1")
@Import({TestcontainersConfiguration.class, FormexFixturesConfiguration.class})
public class ApiSlashCelexApplicationIT {
  private static final ActIdentifier SLASHED = new ActIdentifier("C/2025/03118");

  /** Cellar, which knows only the act with the slash. The comparison's test uses it also. */
  @TestConfiguration(proxyBeanMethods = false)
  public static class SlashedCellar {
    @Bean
    @Primary
    ActSource slashedCellar() {
      var act = slashed();
      return new ActSource() {
        @Override
        public Optional<Act> find(ActIdentifier id) {
          return Optional.of(act).filter(found -> found.id().equals(id));
        }

        @Override
        public Optional<Act> find(Eli eli) {
          return Optional.empty();
        }

        @Override
        public Optional<Act> findByVersion(String celex) {
          return Optional.of(act)
              .filter(found ->
                  found.timeline().versions().stream().anyMatch(v -> v.celex().equals(celex)));
        }
      };
    }
  }

  @LocalServerPort int port;

  @Test
  void linksTheActInOneSegmentWithTheSlashEncodedOnce() {
    var base = "http://127.0.0.1:" + port + "/api/acts/C%2F2025%2F03118";
    var http = RestClient.create();

    var act = get(http, base);

    assertThat(act.at("/_links/self/href").asString()).isEqualTo(base);
    assertThat(act.at("/_links/version-history/href").asString()).isEqualTo("%s/versions", base);
    assertThat(act.at("/_links/av:on/href").asString()).isEqualTo("%s/on/{day}", base);
    assertThat(act.at("/_links/av:history/href").asString())
        .isEqualTo("%s/history/texts/{language}", base);
    assertThat(act.at("/_links/av:amendments/href").asString()).isEqualTo("%s/amendments", base);
    var versions = URI.create(act.at("/_links/version-history/href").asString());
    assertThat(http.get().uri(versions).retrieve().toBodilessEntity().getStatusCode())
        .isEqualTo(HttpStatus.OK);
  }

  @Test
  void linksTheTextOfAVersionWithTheSlashEncodedOnce() {
    var version = "http://127.0.0.1:" + port + "/api/acts/C%2F2025%2F03118/versions/2026-03-22";
    var address = version + "/texts/eng";
    var http = RestClient.create();

    var text = get(http, address);

    assertThat(text.at("/_links/self/href").asString()).isEqualTo(address);
    assertThat(text.at("/_links/up/href").asString()).isEqualTo(version);
    assertThat(text.at("/_links/alternate/href").asString()).isEqualTo("%s/texts/fra", version);
    assertThat(text.at("/_links/av:outline/href").asString()).isEqualTo("%s/outline", address);
  }

  /** Returns the resource when it is ready: the viewer reads the act and its text first. */
  private static JsonNode get(RestClient http, String address) {
    await()
        .atMost(Duration.ofSeconds(60))
        .ignoreExceptions()
        .until(() -> request(http, address).toBodilessEntity().getStatusCode() == HttpStatus.OK);
    return JsonMapper.shared().readTree(request(http, address).body(String.class));
  }

  private static RestClient.ResponseSpec request(RestClient http, String address) {
    return http.get().uri(URI.create(address)).accept(MediaTypes.HAL_JSON).retrieve();
  }

  private static Act slashed() {
    var act = OneActCellar.ACT;
    return new Act(
        SLASHED,
        null,
        act.type(),
        act.titles(),
        act.dateOfDocument(),
        act.inForce(),
        act.endOfValidity(),
        List.of(),
        act.timeline(),
        new ActDates(SLASHED, act.dates().own(), act.dates().amending()),
        act.amendments(),
        act.publications());
  }
}
