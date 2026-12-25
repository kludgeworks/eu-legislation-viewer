// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.ApiConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueApis;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparisons;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Versions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application.ComparedTextService;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.Asking;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.TheChangesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhenItApplies;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.NeighboursOfAText;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.hateoas.autoconfigure.HypermediaAutoConfiguration;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.tomcat.autoconfigure.servlet.TomcatServletWebServerAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests the links of a comparison of an act whose CELEX number has a {@code /}, as a client gets
 * them from Tomcat. See {@code ApiSlashCelexControllerIT} of the catalogue for why this needs a
 * server. The act is the document C/2025/03118 of the OJ C series, with the catalogue and the
 * content mocked.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "server.address=127.0.0.1")
class ApiSlashCelexComparisonControllerIT {
  private static final WhoMadeIt WHO = ComparisonServices.get(WhoMadeIt.class);

  private static final ActIdentifier SLASHED = new ActIdentifier("C/2025/03118");
  private static final TextId EARLIER = new TextId(1);
  private static final TextId LATER = new TextId(2);

  /** The controller of the comparisons, its assemblers and the server. */
  @Configuration(proxyBeanMethods = false)
  @ImportAutoConfiguration({
    TomcatServletWebServerAutoConfiguration.class,
    DispatcherServletAutoConfiguration.class,
    WebMvcAutoConfiguration.class,
    HttpMessageConvertersAutoConfiguration.class,
    JacksonAutoConfiguration.class,
    HypermediaAutoConfiguration.class
  })
  @Import({
    ApiComparisonController.class,
    ApiComparisonAddressResolver.class,
    ApiConfiguration.class,
    FragmentFixtures.ActLinks.class,
    ComparisonLinks.class,
    ComparisonModelAssembler.class,
    ComparisonPreparingModelAssembler.class,
    DifferenceModelAssembler.class,
    ComparedTextService.class
  })
  static class Application {
    @Bean
    WhenItApplies whenItApplies() {
      return ComparisonServices.get(WhenItApplies.class);
    }

    @Bean
    TheChangesOfAnAct theChangesOfAnAct() {
      return ComparisonServices.get(TheChangesOfAnAct.class);
    }

    @Bean
    NeighboursOfAText neighboursOfAText() {
      return ComparisonServices.get(NeighboursOfAText.class);
    }

    @Bean
    WhoMadeIt whoMadeIt() {
      return ComparisonServices.get(WhoMadeIt.class);
    }
  }

  @LocalServerPort int port;
  @MockitoBean Acts acts;
  @MockitoBean Texts texts;
  @MockitoBean Comparisons comparisons;
  @MockitoBean Attributions attributions;
  @MockitoBean Content content;
  @MockitoBean Laws laws;
  @MockitoBean Histories histories;

  @BeforeEach
  void compareTheAct() {
    CatalogueApis.answer(histories, laws);
    var slashed = slashed();
    var versions = slashed.timeline().versions();
    var held = new LinkedHashMap<Version, Text>();
    held.put(versions.get(1), new Text.Ready(EARLIER));
    held.put(versions.get(2), new Text.Ready(LATER));
    var difference = FragmentFixtures.difference();
    var comparison = new Comparison(EARLIER, LATER, List.of(difference), List.of(), null);
    when(acts.find(any(ActIdentifier.class))).thenReturn(Optional.empty());
    when(acts.find(SLASHED)).thenReturn(Optional.of(slashed));
    when(content.outline(any())).thenReturn(Optional.empty());
    when(comparisons.between(EARLIER, LATER)).thenReturn(Optional.of(comparison));
    when(texts.prepare(slashed, Language.ENG))
        .thenReturn(
            new Preparation(
                SLASHED,
                Language.ENG,
                Instant.parse("2021-06-01T08:00:00Z"),
                null,
                held,
                List.of(),
                0));
    when(attributions.of(any(), any(), any(), any(), any()))
        .thenAnswer(asked -> {
          Act act = asked.getArgument(0);
          Versions shown = asked.getArgument(1);
          Version from = asked.getArgument(2);
          Version to = asked.getArgument(3);
          return Optional.of(
              new Attributions.Compared(
                  comparison,
                  LATER,
                  Outline.empty(),
                  Outline.empty(),
                  histories.amended(
                      act,
                      from,
                      to,
                      TextTags.of(Outline.empty(), Tagging.none()),
                      TextTags.of(Outline.empty(), Tagging.none()),
                      shown.language()),
                  List.of(
                      Asking.attributed(
                          WHO,
                          act,
                          shown.included(),
                          from,
                          to,
                          difference,
                          List.of(),
                          List.of()))));
        });
  }

  @Test
  void linksTheComparisonInOneSegmentWithTheSlashEncodedOnce() {
    var act = "http://127.0.0.1:" + port + "/api/acts/C%2F2025%2F03118";
    var address = act + "/comparisons/2021-03-15..2021-12-31/texts/eng";
    var http = RestClient.create();

    var comparison = get(http, address);

    assertThat(comparison.at("/_links/self/href").asString()).isEqualTo(address);
    assertThat(comparison.at("/_links/av:difference/href").asString())
        .isEqualTo("%s/differences/{+difference}", address);
    assertThat(comparison.at("/_embedded/item/0/_links/self/href").asString())
        .isEqualTo("%s/differences/anx/pnt_1.2", address);
    var followed = http.get().uri(URI.create(address)).retrieve().toBodilessEntity();
    assertThat(followed.getStatusCode()).isEqualTo(HttpStatus.OK);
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
