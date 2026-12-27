// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiSlashCelexApplicationIT;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixturesConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.TestcontainersConfiguration;
import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests the links of a comparison of an act whose CELEX number has a {@code /}, as a client gets
 * them from Tomcat. See {@link ApiSlashCelexApplicationIT} for why this needs a server. The act is
 * 2015/1998 of the recorded Cellar with the CELEX number C/2025/03118 of the OJ C series, compared
 * in English between the converter's fixtures of 22 March and 1 October 2026.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "server.address=127.0.0.1")
@Import({
  TestcontainersConfiguration.class,
  FormexFixturesConfiguration.class,
  ApiSlashCelexApplicationIT.SlashedCellar.class
})
class ApiSlashCelexComparisonApplicationIT {
  @LocalServerPort int port;

  @Test
  void linksTheComparisonInOneSegmentWithTheSlashEncodedOnce() {
    var act = "http://127.0.0.1:" + port + "/api/acts/C%2F2025%2F03118";
    var address = act + "/comparisons/2026-03-22..2026-10-01/texts/eng";
    var http = RestClient.create();

    var comparison = get(http, address);

    assertThat(comparison.at("/_links/self/href").asString()).isEqualTo(address);
    assertThat(comparison.at("/_links/av:difference/href").asString())
        .isEqualTo("%s/differences/{+difference}", address);
    assertThat(comparison.at("/_embedded/item/0/_links/self/href").asString())
        .isEqualTo("%s/differences/anx/pnt_8.1.2.3/pnt_c", address);
    var followed = http.get().uri(URI.create(address)).retrieve().toBodilessEntity();
    assertThat(followed.getStatusCode()).isEqualTo(HttpStatus.OK);
  }

  /**
   * Returns the resource when it is ready: the viewer reads the act and compares its texts first.
   */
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
}
