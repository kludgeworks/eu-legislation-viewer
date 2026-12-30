// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiActTesting.json;
import static dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiActTesting.texts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.ApiConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.io.UnsupportedEncodingException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Tests the search of the API, with the search mocked. A search for words that include "security"
 * finds 2015/1998 and 2026/449, which amends it ({@link OneActCellar#found}).
 */
@Kind.ControllerIT(ApiSearchController.class)
@Import({ApiConfiguration.class, SearchModelAssembler.class})
class ApiSearchControllerIT {
  @Autowired MockMvcTester mvc;
  @MockitoBean Searches search;

  @BeforeEach
  void search() {
    when(search.matching(any())).thenAnswer(asked -> OneActCellar.found(asked.getArgument(0)));
  }

  @Test
  void saysWhatWasSearchedForAndHowToPage() throws UnsupportedEncodingException {
    var answer = json(mvc.get().uri("/api/acts?q=Aviation, security!").exchange());

    assertThat(texts(answer.at("/words"), "")).containsExactly("aviation", "security");
    assertThat(answer.at("/type").asString()).isEqualTo("all");
    assertThat(answer.at("/page").asInt()).isEqualTo(1);
    assertThat(answer.at("/size").asInt()).isEqualTo(20);
    assertThat(answer.at("/more").asBoolean()).isFalse();
    assertThat(answer.at("/_links/self/href").asString())
        .startsWith("http://localhost/api/acts?q=")
        .endsWith("&type=all&page=1");
    assertThat(answer.at("/_links/next").isMissingNode()).isTrue();
    assertThat(answer.at("/_links/prev").isMissingNode()).isTrue();
  }

  @Test
  void givesTheClosestMatchFirst() throws UnsupportedEncodingException {
    var answer = json(mvc.get().uri("/api/acts?q=Aviation, security!").exchange());

    assertThat(texts(answer.at("/acts"), "/celex")).containsExactly("32015R1998", "32026R0449");
    assertThat(answer.at("/acts/0/eli").asString()).isEqualTo("reg_impl/2015/1998");
    assertThat(answer.at("/acts/0/amends")).isEmpty();
    assertThat(texts(answer.at("/acts/1/amends"), "/celex")).containsExactly("32015R1998");
  }

  @Test
  void linksThePageBeforeAndThePageAfter() throws UnsupportedEncodingException {
    doReturn(new Searches.Found(List.of(OneActCellar.AMENDING), true)).when(search).matching(any());

    var links =
        json(mvc.get().uri("/api/acts?q=security&type=amending&page=2").exchange()).at("/_links");

    assertThat(links.at("/next/href").asString())
        .isEqualTo("http://localhost/api/acts?q=security&type=amending&page=3");
    assertThat(links.at("/prev/href").asString())
        .isEqualTo("http://localhost/api/acts?q=security&type=amending&page=1");
  }

  @Test
  void answersBadRequestForNoWordsAKindThatDoesNotExistAndAPageBeforeTheFirst() {
    for (var uri :
        List.of(
            "/api/acts?q=...", "/api/acts?q=security&type=treaty", "/api/acts?q=security&page=0")) {
      assertThat(mvc.get().uri(uri)).as(uri).hasStatus(HttpStatus.BAD_REQUEST);
    }
  }
}
