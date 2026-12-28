// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.testing;

import static org.awaitility.Awaitility.await;

import java.net.URI;
import java.time.Duration;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Gets a resource of the API from a running viewer. */
public final class ReadyResources {

  private ReadyResources() {}

  /** Returns the resource when it is ready: the viewer reads the act and its texts first. */
  public static JsonNode get(RestClient http, String address) {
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
