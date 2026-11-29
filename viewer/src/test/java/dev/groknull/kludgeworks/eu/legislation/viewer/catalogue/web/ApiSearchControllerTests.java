// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiActTesting.json;
import static dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiActTesting.texts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.ApiConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ResourceType;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiSearchController.MatchModel;
import java.io.UnsupportedEncodingException;
import java.lang.reflect.InvocationTargetException;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests the search of the API, with the search mocked. A search for words that include "security"
 * finds 2015/1998 and 2026/449, which amends it ({@link OneActCellar#found}).
 */
@WebMvcTest(ApiSearchController.class)
@Import({ApiConfiguration.class, SearchModelAssembler.class})
class ApiSearchControllerTests {
  @Autowired MockMvcTester mvc;
  @MockitoBean Searches search;

  @BeforeEach
  void search() {
    when(search.matching(any()))
        .thenAnswer(asked -> OneActCellar.found(asked.getArgument(0, Searches.Query.class)));
  }

  @Test
  void givesTheActsThatTheWordsFindTheClosestMatchFirst() throws UnsupportedEncodingException {
    var answer = json(mvc.get().uri("/api/acts?q=Aviation, security!").exchange());

    assertThat(texts(answer.at("/words"), "")).containsExactly("aviation", "security");
    assertThat(answer.at("/type").asString()).isEqualTo("all");
    assertThat(answer.at("/page").asInt()).isEqualTo(1);
    assertThat(answer.at("/size").asInt()).isEqualTo(20);
    assertThat(answer.at("/more").asBoolean()).isFalse();
    assertThat(texts(answer.at("/acts"), "/celex")).containsExactly("32015R1998", "32026R0449");
    assertThat(answer.at("/acts/0/eli").asString()).isEqualTo("reg_impl/2015/1998");
    assertThat(answer.at("/acts/0/amends")).isEmpty();
    assertThat(texts(answer.at("/acts/1/amends"), "/celex")).containsExactly("32015R1998");
    assertThat(answer.at("/_links/self/href").asString())
        .startsWith("http://localhost/api/acts?q=")
        .endsWith("&type=all&page=1");
    assertThat(answer.at("/_links/next").isMissingNode()).isTrue();
    assertThat(answer.at("/_links/prev").isMissingNode()).isTrue();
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
        new String[] {
          "/api/acts?q=...", "/api/acts?q=security&type=treaty", "/api/acts?q=security&page=0"
        }) {
      assertThat(mvc.get().uri(uri)).as(uri).hasStatus(HttpStatus.BAD_REQUEST);
    }
  }

  /** The API gives each fact of an act that a search found: the home page shows a part of them. */
  @Test
  void givesEachFactOfAnActThatASearchFound() {
    var given = values(JsonMapper.shared().valueToTree(MatchModel.of(OneActCellar.AMENDING)));
    var facts = new TreeSet<String>();
    facts(OneActCellar.AMENDING, facts);

    assertThat(facts).isNotEmpty();
    assertThat(facts.stream().filter(fact -> !given.contains(fact))).isEmpty();
  }

  /** Adds each fact of {@code value}, a part of a match, to {@code facts}, as the API writes it. */
  private static void facts(Object value, Set<String> facts) {
    switch (value) {
      case String text -> facts.add(text);
      case Boolean flag -> facts.add(flag.toString());
      case ActIdentifier act -> facts.add(act.celex());
      case Eli eli -> facts.add(eli.path());
      case ResourceType type -> facts.add(type.code());
      case Collection<?> each -> each.forEach(one -> facts(one, facts));
      case Record part -> {
        for (var component : part.getClass().getRecordComponents()) {
          try {
            var held = component.getAccessor().invoke(part);
            if (held != null) {
              facts(held, facts);
            }
          } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException(e);
          }
        }
      }
      default -> throw new IllegalStateException("A fact of an unknown type: " + value.getClass());
    }
  }

  /** Returns each value in {@code answer}, as text. */
  private static Set<String> values(JsonNode answer) {
    var values = new HashSet<String>();
    if (answer.isContainer()) {
      answer.forEach(each -> values.addAll(values(each)));
    } else if (!answer.isNull()) {
      values.add(answer.asString());
    }
    return values;
  }
}
