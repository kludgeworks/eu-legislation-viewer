// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.grafana.LgtmStackContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Shows the app's traces and metrics when it runs locally. Grafana's OpenTelemetry stack runs in a
 * container. The stack is LGTM: Loki, Grafana, Tempo and Mimir. Boot's service connection gives the
 * app its OTLP endpoints. The container logs the address of Grafana when it starts, in the line
 * "Access to the Grafana dashboard". The login is admin, with the password admin.
 */
@TestConfiguration(proxyBeanMethods = false)
class ObservabilityContainers {
  // Docker uses the digest and ignores the tag: always change both together.
  // For the digest of a tag, run: docker buildx imagetools inspect grafana/otel-lgtm:0.36.0
  private static final DockerImageName LGTM =
      DockerImageName.parse(
              "grafana/otel-lgtm:0.36.0@sha256:57c04cbd8e7022f32bb84c4ac005d79baf8b08e2c5be44facf11f5f1f9944ba2")
          .asCompatibleSubstituteFor("grafana/otel-lgtm");

  @Bean
  @ServiceConnection
  LgtmStackContainer lgtmContainer() {
    return new LgtmStackContainer(LGTM).withReuse(true);
  }
}
