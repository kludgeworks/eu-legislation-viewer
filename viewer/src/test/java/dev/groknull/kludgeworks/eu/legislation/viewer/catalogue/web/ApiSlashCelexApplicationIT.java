// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.ActSource;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixturesConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.ReadyResources;
import java.net.URI;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

/**
 * Tests the links of an act whose CELEX number has a {@code /}, as a client gets them from Tomcat,
 * which gives the {@code /} as {@code %2F} in the address. A test with {@code @WebMvcTest} cannot
 * show this: its request has no Tomcat, which gives the servlet path that the links are built from.
 * The act is 2015/1998 of the recorded Cellar with the CELEX number C/2025/03118 of the OJ C
 * series, and its texts are the converter's fixtures.
 */
@Kind.ApplicationIT
@Import(FormexFixturesConfiguration.class)
public class ApiSlashCelexApplicationIT {
  /** Cellar, which knows only the act with the slash. The comparison's test uses it also. */
  @TestConfiguration(proxyBeanMethods = false)
  public static class SlashedCellar {
    @Bean
    @Primary
    ActSource slashedCellar() {
      var act = SlashedAct.act();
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

    var act = ReadyResources.get(http, base);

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

    var text = ReadyResources.get(http, address);

    assertThat(text.at("/_links/self/href").asString()).isEqualTo(address);
    assertThat(text.at("/_links/up/href").asString()).isEqualTo(version);
    assertThat(text.at("/_links/alternate/href").asString()).isEqualTo("%s/texts/fra", version);
    assertThat(text.at("/_links/av:outline/href").asString()).isEqualTo("%s/outline", address);
  }
}
