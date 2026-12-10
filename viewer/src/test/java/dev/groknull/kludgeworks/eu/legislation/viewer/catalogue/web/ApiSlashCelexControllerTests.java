// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.ApiConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.PublicText;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.image.Images;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.hateoas.autoconfigure.HypermediaAutoConfiguration;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.tomcat.autoconfigure.servlet.TomcatServletWebServerAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests the links of an act whose CELEX number has a {@code /}, as a client gets them from Tomcat,
 * which gives the {@code /} as {@code %2F} in the address. A test with {@code @WebMvcTest} cannot
 * show this: its request has no Tomcat, which gives the servlet path that the links are built from.
 * The act is the document C/2025/03118 of the OJ C series, with the catalogue mocked.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "server.address=127.0.0.1")
class ApiSlashCelexControllerTests {
  private static final ActIdentifier SLASHED = new ActIdentifier("C/2025/03118");

  /** The controller of the act, its assemblers and the server. */
  @SpringBootConfiguration
  @ImportAutoConfiguration({
    TomcatServletWebServerAutoConfiguration.class,
    DispatcherServletAutoConfiguration.class,
    WebMvcAutoConfiguration.class,
    HttpMessageConvertersAutoConfiguration.class,
    JacksonAutoConfiguration.class,
    HypermediaAutoConfiguration.class
  })
  @Import({
    ApiActController.class,
    ApiVersionController.class,
    ApiTextController.class,
    ApiActAddressResolver.class,
    ApiConfiguration.class,
    CataloguedTesting.class,
    ApiActTesting.Assemblers.class
  })
  static class Application {}

  @LocalServerPort int port;
  @MockitoBean Acts acts;
  @MockitoBean Texts texts;
  @MockitoBean Content content;
  @MockitoBean Images images;

  @BeforeEach
  void findTheAct() {
    when(acts.find(any(ActIdentifier.class))).thenReturn(Optional.empty());
    var act = slashed();
    when(acts.find(SLASHED)).thenReturn(Optional.of(act));
    var stored = new TextId(7);
    var states = new LinkedHashMap<Version, Text>();
    states.put(act.timeline().versions().get(1), new Text.Ready(stored));
    when(texts.prepare(act, Language.ENG))
        .thenReturn(
            new Preparation(
                SLASHED,
                Language.ENG,
                Instant.parse("2021-06-01T08:00:00Z"),
                null,
                states,
                List.of(),
                0));
    when(images.version()).thenReturn("v1");
    when(content.publicText(stored))
        .thenReturn(
            Optional.of(
                new PublicText(null, List.of(), List.of(), List.of(), List.of(), List.of())));
    when(content.outline(stored))
        .thenReturn(Optional.of(new Outline(List.of(), List.of(), Tagging.none())));
  }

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
    var version = "http://127.0.0.1:" + port + "/api/acts/C%2F2025%2F03118/versions/2021-03-15";
    var address = version + "/texts/eng";
    var http = RestClient.create();

    var text = get(http, address);

    assertThat(text.at("/_links/self/href").asString()).isEqualTo(address);
    assertThat(text.at("/_links/up/href").asString()).isEqualTo(version);
    assertThat(text.at("/_links/alternate/href").asString()).isEqualTo("%s/texts/fra", version);
    assertThat(text.at("/_links/av:outline/href").asString()).isEqualTo("%s/outline", address);
  }

  private static JsonNode get(RestClient http, String address) {
    var body =
        http.get()
            .uri(URI.create(address))
            .accept(MediaTypes.HAL_JSON)
            .retrieve()
            .body(String.class);
    return JsonMapper.shared().readTree(body);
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
