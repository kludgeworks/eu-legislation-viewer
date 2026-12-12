// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Lookups;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ResourceType;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import java.io.UnsupportedEncodingException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Tests the page Find, with the lookups and the search mocked. The acts are those of the sample
 * data: 2015/1998 ({@link OneActCellar}) and 2016/679 and 185/2010, as Cellar's recorded answers
 * make them ({@link RecordedActs}). The time limit of a lookup is short in the test.
 */
@WebMvcTest(controllers = FindController.class, properties = "viewer.find.time-limit=300ms")
@Import(ControllerTesting.class)
class FindControllerTests {
  private static final String AVIATION_SECURITY = "/eli/reg_impl/2015/1998/eng";
  private static final ActIdentifier GDPR = new ActIdentifier("32016R0679");

  @Autowired MockMvcTester mvc;
  @MockitoBean Lookups lookups;
  @MockitoBean Searches searches;

  @BeforeEach
  void acts() {
    when(lookups.lookUp(any(ActIdentifier.class))).thenReturn(found(Optional.empty()));
    when(lookups.lookUp(any(Eli.class))).thenReturn(found(Optional.empty()));
    when(lookups.lookUpByVersion(anyString())).thenReturn(found(Optional.empty()));
    when(lookups.lookUp(OneActCellar.CELEX)).thenReturn(found(Optional.of(OneActCellar.ACT)));
    when(lookups.lookUp(OneActCellar.ELI)).thenReturn(found(Optional.of(OneActCellar.ACT)));
    when(lookups.lookUpByVersion("02015R1998-20260322"))
        .thenReturn(found(Optional.of(OneActCellar.ACT)));
    when(searches.matching(any())).thenReturn(new Searches.Found(List.of(), false));
  }

  @Test
  void givesTheFieldWithItsLabelItsButtonAndWhatItTakes() throws UnsupportedEncodingException {
    var result = mvc.get().uri("/").exchange();

    assertThat(result).hasStatusOk().hasContentType("text/html;charset=UTF-8");
    var page = Jsoup.parse(result.getResponse().getContentAsString());
    assertThat(page.title()).isEqualTo("Find an act · Amendment viewer");
    var form = page.select("main form[role=search]");
    assertThat(form.attr("action")).isEqualTo("/");
    assertThat(form.select("h1 label").text()).isEqualTo("Find an act");
    assertThat(form.select("input[type=search]").attr("name")).isEqualTo("q");
    assertThat(form.select("input").hasAttr("autofocus")).isTrue();
    assertThat(form.select("button[type=submit]").text()).isEqualTo("Find");
    assertThat(form.select("p.takes").text())
        .isEqualTo(
            "Type a number such as 2015/1998, a CELEX number, an ELI or an address of EUR-Lex.");
    assertThat(form.select("input").attr("aria-describedby"))
        .isEqualTo(form.select("p.takes").attr("id"));
    assertThat(page.select("main > div > *")).as("the page has only the field").hasSize(1);
    assertThat(page.select("nav.site-bar form[role=search]")).as("the field of the bar").isEmpty();
    assertThat(page.select("nav.site-bar a.name").attr("href")).isEqualTo("/");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "32015R1998",
        "http://data.europa.eu/eli/reg_impl/2015/1998/oj",
        "reg_impl/2015/1998",
        "https://eur-lex.europa.eu/eli/reg_impl/2015/1998/oj",
        "https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:32015R1998",
        "https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX%3A32015R1998",
        "https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:02015R1998-20260322",
        "http://127.0.0.1:8080/eli/reg_impl/2015/1998/eng/adopted"
      })
  void goesToTheActAfterItsLastAmendingAct(String typed) {
    assertThat(find(typed)).hasStatus(HttpStatus.SEE_OTHER).hasRedirectedUrl(AVIATION_SECURITY);
  }

  @Test
  void goesToTheActThatANumberNames() {
    when(searches.identified("2015/1998")).thenReturn(Optional.of(OneActCellar.CELEX));

    assertThat(find("2015/1998"))
        .hasStatus(HttpStatus.SEE_OTHER)
        .hasRedirectedUrl(AVIATION_SECURITY);
  }

  @Test
  void goesToTheActThatACitationNames() {
    when(searches.identified("Regulation (EU) 2016/679")).thenReturn(Optional.of(GDPR));
    when(lookups.lookUp(GDPR)).thenReturn(found(Optional.of(RecordedActs.act(GDPR))));

    assertThat(find("Regulation (EU) 2016/679"))
        .hasStatus(HttpStatus.SEE_OTHER)
        .hasRedirectedUrl("/eli/reg/2016/679/eng");
  }

  /**
   * 185/2010 is the number of a regulation and of a decision (the rule a-citation-goes-to-one-act).
   * The titles are Cellar's.
   */
  @Test
  void listsTheActsThatShareANumber() throws UnsupportedEncodingException {
    when(searches.matching(any()))
        .thenReturn(new Searches.Found(List.of(regulation(), decision()), true));

    var result = find("185/2010");

    assertThat(result).hasStatusOk();
    var page = page(result);
    var acts = page.select("main ol.matches > li");
    assertThat(acts).hasSize(2);
    assertThat(acts.select("a").eachAttr("href"))
        .containsExactly("/eli/reg/2010/185/eng", "/eli/dec/2010/185/eng");
    assertThat(acts.get(0).select(".number").text()).isEqualTo("185/2010");
    assertThat(acts.get(0).select(".title").text()).isEqualTo(regulation().title());
    assertThat(acts.get(1).select(".number").text()).isEqualTo("2010/185");
    assertThat(page.select("main a[rel=next]").attr("href")).isEqualTo("/?q=185%2F2010&page=2");
    assertThat(page.select("main input[name=q]").attr("value")).isEqualTo("185/2010");
    verify(lookups, never()).lookUp(any(ActIdentifier.class));
  }

  @Test
  void asksTheSearchForThePageOfMatches() {
    when(searches.matching(any())).thenReturn(new Searches.Found(List.of(decision()), false));

    assertThat(mvc.get().uri("/").param("q", "185/2010").param("page", "2")).hasStatusOk();

    verify(searches)
        .matching(
            Searches.Query.of("185/2010", Searches.Kind.ALL, FindController.PAGE_SIZE, 20)
                .orElseThrow());
  }

  /** The text of the list has no identifier of the data: no CELEX number, no ELI. */
  @Test
  void listsNoIdentifierOfTheData() throws UnsupportedEncodingException {
    when(searches.matching(any()))
        .thenReturn(new Searches.Found(List.of(regulation(), decision()), false));

    var text = page(find("185/2010")).select("main").text();

    assertThat(text).doesNotContain("32010R0185", "32010D0185", "reg/2010/185", "dec/2010/185");
  }

  @Test
  void saysThatNoActWasFoundAndKeepsWhatTheReaderTyped() throws UnsupportedEncodingException {
    var result = find("2015/1999");

    assertThat(result).hasStatus(HttpStatus.NOT_FOUND).hasContentType("text/html;charset=UTF-8");
    var page = page(result);
    assertThat(page.select("main input[name=q]").attr("value")).isEqualTo("2015/1999");
    assertThat(page.select("main p.answer").text())
        .isEqualTo("The viewer found no act for this text.");
    assertThat(page.select("main p.takes")).hasSize(1);
  }

  @Test
  void saysThatNoActHasAnIdentifierThatNoActHas() {
    assertThat(find("32015R9999")).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(find("http://data.europa.eu/eli/reg/2015/9999/oj")).hasStatus(HttpStatus.NOT_FOUND);
  }

  @Test
  void waitsForTheLookupAtMostTheTimeLimit() throws UnsupportedEncodingException {
    when(lookups.lookUp(new ActIdentifier("32026R0449"))).thenReturn(new CompletableFuture<>());

    var result = find("32026R0449");

    assertThat(result).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
    var page = page(result);
    assertThat(page.select("main p.answer").text())
        .isEqualTo("The Publications Office did not answer yet. Try again.");
    assertThat(page.select("main input[name=q]").attr("value")).isEqualTo("32026R0449");
    assertThat(page.select("meta[http-equiv=refresh], script[src*=find]")).isEmpty();
  }

  @Test
  void saysThatThePublicationsOfficeDidNotAnswer() {
    when(lookups.lookUp(new ActIdentifier("32026R0449")))
        .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Read timed out")));

    assertThat(find("32026R0449")).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
  }

  /** Constructed: 2015/1998 without its ELI. No act of the sample data has no ELI. */
  @Test
  void givesNoPageForAnActWithNoEli() throws UnsupportedEncodingException {
    var act = withoutEli(OneActCellar.ACT);
    when(lookups.lookUp(OneActCellar.CELEX)).thenReturn(found(Optional.of(act)));

    var result = find("32015R1998");

    assertThat(result).hasStatusOk();
    var answer = page(result).select("main div.answer");
    assertThat(answer.select(".number").text()).isEqualTo("2015/1998");
    assertThat(answer.select(".title").text())
        .startsWith("Commission Implementing Regulation (EU) 2015/1998");
    assertThat(answer.text()).contains("The viewer has no page for this act yet.");
    assertThat(answer.select("a").eachAttr("href"))
        .containsExactly("https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:32015R1998");
  }

  @Test
  void givesTheFieldForSpacesOnly() {
    assertThat(find("   ")).hasStatusOk();
  }

  private MvcTestResult find(String typed) {
    return mvc.get().uri("/").param("q", typed).exchange();
  }

  private static Document page(MvcTestResult result) throws UnsupportedEncodingException {
    return Jsoup.parse(result.getResponse().getContentAsString());
  }

  private static CompletableFuture<Optional<Act>> found(Optional<Act> act) {
    return CompletableFuture.completedFuture(act);
  }

  private static Searches.Match regulation() {
    return new Searches.Match(
        new ActIdentifier("32010R0185"),
        new Eli("reg/2010/185"),
        new ResourceType("REG"),
        "Commission Regulation (EU) No 185/2010 of 4 March 2010 laying down detailed measures for"
            + " the implementation of the common basic standards on aviation security (Text with"
            + " EEA relevance)",
        false,
        List.of());
  }

  private static Searches.Match decision() {
    return new Searches.Match(
        new ActIdentifier("32010D0185"),
        new Eli("dec/2010/185"),
        new ResourceType("DEC"),
        "2010/185/CFSP: Political and Security Committee Decision Atalanta/2/2010 of 23 March 2010"
            + " on the appointment of an EU Force Commander for the European Union military"
            + " operation to contribute to the deterrence, prevention and repression of acts of"
            + " piracy and armed robbery off the Somalia coast (Atalanta)",
        false,
        List.of());
  }

  private static Act withoutEli(Act act) {
    return new Act(
        act.id(),
        null,
        act.type(),
        act.titles(),
        act.dateOfDocument(),
        act.inForce(),
        act.endOfValidity(),
        act.repealedBy(),
        act.timeline(),
        act.dates(),
        act.amendments(),
        act.publications());
  }
}
