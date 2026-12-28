// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiSlashCelexApplicationIT;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixturesConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.ReadyResources;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

/**
 * Tests the links of a comparison of an act whose CELEX number has a {@code /}, as a client gets
 * them from Tomcat. See {@link ApiSlashCelexApplicationIT} for why this needs a server. The act is
 * 2015/1998 of the recorded Cellar with the CELEX number C/2025/03118 of the OJ C series, compared
 * in English between the converter's fixtures of 22 March and 1 October 2026.
 */
@Kind.ApplicationIT
@Import({FormexFixturesConfiguration.class, ApiSlashCelexApplicationIT.SlashedCellar.class})
class ApiSlashCelexComparisonApplicationIT {
  @LocalServerPort int port;

  @Test
  void linksTheComparisonInOneSegmentWithTheSlashEncodedOnce() {
    var act = "http://127.0.0.1:" + port + "/api/acts/C%2F2025%2F03118";
    var address = act + "/comparisons/2026-03-22..2026-10-01/texts/eng";
    var http = RestClient.create();

    var comparison = ReadyResources.get(http, address);

    assertThat(comparison.at("/_links/self/href").asString()).isEqualTo(address);
    assertThat(comparison.at("/_links/av:difference/href").asString())
        .isEqualTo("%s/differences/{+difference}", address);
    assertThat(comparison.at("/_embedded/item/0/_links/self/href").asString())
        .isEqualTo("%s/differences/anx/pnt_8.1.2.3/pnt_c", address);
    var followed = http.get().uri(URI.create(address)).retrieve().toBodilessEntity();
    assertThat(followed.getStatusCode()).isEqualTo(HttpStatus.OK);
  }
}
