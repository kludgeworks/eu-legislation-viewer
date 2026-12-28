// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.NamedActService;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.io.UnsupportedEncodingException;
import java.util.Objects;
import java.util.Optional;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.client.ResourceAccessException;

/**
 * Tests the controller of the home page alone, with {@code @WebMvcTest} and the modules mocked. The
 * tests check the "Find an act" box. A CELEX number or an ELI goes straight to the act. Words from
 * a title list the acts that have them. The acts and the search results come from {@link
 * OneActCellar}: 2015/1998, and 2026/449, which amends it.
 */
@Kind.ControllerIT(HomeController.class)
@Import({ControllerTesting.class, NamedActService.class})
class HomeControllerIT {
  private static final String READ = "/eli/reg_impl/2015/1998/eng";

  @Autowired MockMvcTester mvc;
  @MockitoBean Acts acts;
  @MockitoBean Searches search;

  @BeforeEach
  void cellar() {
    when(acts.find(OneActCellar.CELEX)).thenReturn(Optional.of(OneActCellar.ACT));
    when(acts.find(OneActCellar.ELI)).thenReturn(Optional.of(OneActCellar.ACT));
    when(acts.catalogued(OneActCellar.CELEX)).thenReturn(Optional.of(OneActCellar.ACT));
    when(acts.catalogued(OneActCellar.ELI)).thenReturn(Optional.of(OneActCellar.ACT));
    when(search.matching(any())).thenAnswer(asked -> OneActCellar.found(asked.getArgument(0)));
  }

  @Test
  void hasTheFindAnActBoxAndNoOtherInTheSiteBar() {
    var page = page(mvc.get().uri("/").exchange());

    assertThat(page.select("form.find-act input[name=q]")).hasSize(1);
    assertThat(page.select("nav.site-bar form.find")).isEmpty();
  }

  @Test
  void goesStraightToTheActForItsCelexNumber() {
    assertThat(mvc.get().uri("/?q=32015r1998"))
        .hasStatus(HttpStatus.SEE_OTHER)
        .headers()
        .hasValue(HttpHeaders.LOCATION, READ);
  }

  @Test
  void opensACitedActAndRespectsTheKindOnAFilteredSearch() {
    when(search.identified("2015/1998")).thenReturn(Optional.of(OneActCellar.CELEX));
    assertThat(mvc.get().uri("/?q=2015/1998"))
        .hasStatus(HttpStatus.SEE_OTHER)
        .headers()
        .hasValue(HttpHeaders.LOCATION, READ);
    assertThat(mvc.get().uri("/?q=2015/1998&type=directive")).hasStatusOk();
  }

  @Test
  void goesStraightToTheActForItsEli() {
    assertThat(mvc.get().uri("/?q=http://data.europa.eu/eli/reg_impl/2015/1998/oj"))
        .hasStatus(HttpStatus.SEE_OTHER)
        .headers()
        .hasValue(HttpHeaders.LOCATION, READ);
    assertThat(mvc.get().uri("/?q=eli/reg_impl/2015/1998"))
        .hasStatus(HttpStatus.SEE_OTHER)
        .headers()
        .hasValue(HttpHeaders.LOCATION, READ);
  }

  @Test
  void saysAtOnceThatItLooksUpAnActTheCatalogueDoesntHaveYet() {
    when(acts.catalogued(OneActCellar.CELEX)).thenReturn(Optional.empty());

    var page = page(mvc.get().uri("/?q=32015R1998").exchange());

    var looking = page.select("#looking");
    assertThat(page.select(".looking > p").eachText())
        .containsExactly(
            "The viewer gets 2015/1998 from the Publications Office…",
            "The Publications Office is slow to answer.");
    // The stream says when the lookup ends. If it found the act (done), the page asks the lookup
    // address, which goes to the act.
    assertThat(looking.attr("hx-get")).isEqualTo("/lookup?q=32015R1998");
    // htmx follows the redirect to the act, and shows the address of the act.
    assertThat(looking.attr("hx-push-url")).isEqualTo("true");
    assertThat(looking.attr("hx-trigger")).isEqualTo("done");
    assertThat(
            Objects.requireNonNull(looking.selectFirst("[hx-sse:connect]")).attr("hx-sse:connect"))
        .isEqualTo("/lookup/events?q=32015R1998");
    assertThat(page.select("noscript meta").attr("content"))
        .isEqualTo("0;url=/lookup?q=32015R1998");
    // If the request times out, the page shows what can help.
    assertThat(looking.select("template.failed a").eachAttr("href"))
        .containsExactly(
            "/?q=32015R1998",
            "https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:32015R1998");
  }

  @Test
  void saysThatThePublicationsOfficeDidntAnswerALookup() {
    when(acts.catalogued(OneActCellar.CELEX)).thenReturn(Optional.empty());
    when(acts.find(OneActCellar.CELEX)).thenThrow(new ResourceAccessException("Read timed out"));

    var result = mvc.get().uri("/lookup?q=32015R1998").header("HX-Request", "true").exchange();

    assertThat(result).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
    var failure =
        Objects.requireNonNull(Jsoup.parse(body(result)).selectFirst("main .failure-panel"));
    assertThat(failure.select("h2").text()).isEqualTo("The lookup got no answer");
    assertThat(failure.select("a").eachText())
        .containsExactly("Try again", "Read it on EUR-Lex ↗ (opens EUR-Lex)");
    assertThat(failure.select("a").eachAttr("href")).first().isEqualTo("/?q=32015R1998");
  }

  @Test
  void streamsDoneWhenTheLookupFoundTheAct() {
    when(acts.find(OneActCellar.CELEX)).thenReturn(Optional.of(OneActCellar.ACT));

    assertThat(body(mvc.get().uri("/lookup/events?q=32015R1998").exchange()))
        .contains("event:done");
  }

  @Test
  void streamsThatNoActHasTheNumber() {
    when(acts.find(OneActCellar.CELEX)).thenReturn(Optional.empty());

    var message = body(mvc.get().uri("/lookup/events?q=32015R1998").exchange());

    assertThat(message).doesNotContain("event:done").contains("hx-target=\"#looking\"");
    assertThat(Jsoup.parse(message).select("p.none").text())
        .isEqualTo("No act has the CELEX number or ELI 32015R1998.");
  }

  @Test
  void goesToTheActItLookedUp() {
    assertThat(mvc.get().uri("/lookup?q=32015R1998"))
        .hasStatus(HttpStatus.SEE_OTHER)
        .headers()
        .hasValue(HttpHeaders.LOCATION, READ);
  }

  @Test
  void sendsOtherWordsToBeLookedUpToTheirResults() {
    assertThat(mvc.get().uri("/lookup?q=air cargo"))
        .hasStatus(HttpStatus.SEE_OTHER)
        .headers()
        .hasValue(HttpHeaders.LOCATION, "/?q=air+cargo");
  }

  @Test
  void saysNoActHasACelexNumberCellarDoesntKnow() {
    // This is 185/2010. The stand-in Cellar knows only 2015/1998.
    assertThat(page(mvc.get().uri("/?q=32010R0185").exchange()).select(".looking > .line").text())
        .isEqualTo("The viewer gets 185/2010 from the Publications Office…");
    assertThat(page(mvc.get().uri("/lookup?q=32010R0185").exchange()).select(".none").text())
        .isEqualTo("No act has the CELEX number or ELI 32010R0185.");
  }

  /** The Set-Cookie header keeps the search for the way back to it from the pages of an act. */
  @Test
  void keepsTheLastSearchInACookie() {
    var result = mvc.get().uri("/").param("q", "Aviation security").exchange();

    assertThat(result).hasStatusOk();
    assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
        .singleElement()
        .asString()
        .startsWith("search=q=Aviation+security;");
  }

  @Test
  void findsNoKindOfActThereIsnt() {
    assertThat(mvc.get().uri("/?q=aviation&type=treaty")).hasStatus(HttpStatus.NOT_FOUND);
  }

  static Document page(MvcTestResult result) {
    assertThat(result).hasStatusOk();
    return Jsoup.parse(body(result));
  }

  private static String body(MvcTestResult result) {
    try {
      return result.getResponse().getContentAsString();
    } catch (UnsupportedEncodingException e) {
      throw new IllegalStateException(e);
    }
  }
}
