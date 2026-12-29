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
import dev.groknull.kludgeworks.eu.legislation.viewer.cellar.CellarException;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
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
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.client.HttpServerErrorException;

/**
 * Tests what HTTP shows of the page Find, with the lookups and the search mocked. The acts are
 * those of the sample data: 2015/1998 ({@link OneActCellar}) and 2016/679, as Cellar's recorded
 * answers make them ({@link RecordedActs}). The time limit of a lookup is short in the test.
 */
@Kind.ControllerIT(FindController.class)
@TestPropertySource(properties = "viewer.find.time-limit=300ms")
@Import(ControllerTesting.class)
class FindControllerIT {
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
    when(searches.numbered(anyString())).thenReturn(Optional.empty());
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
            "Type the number of an act, such as 2016/679, a CELEX number, an ELI, an address of"
                + " EUR-Lex, or words of its title.");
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

  /** The search gives the acts that a number names; its rules have their own tests. */
  @Test
  void goesToTheOneActThatANumberNames() {
    when(searches.numbered("Regulation (EU) 2016/679")).thenReturn(Optional.of(List.of(gdpr())));
    when(lookups.lookUp(GDPR)).thenReturn(found(Optional.of(RecordedActs.act(GDPR))));

    assertThat(find("Regulation (EU) 2016/679"))
        .hasStatus(HttpStatus.SEE_OTHER)
        .hasRedirectedUrl("/eli/reg/2016/679/eng");
    verify(searches, never()).matching(any());
  }

  /**
   * 2015/98 is the number as written of Regulation (EC) No 2015/98 and of Delegated Regulation (EU)
   * 2015/98 (the rule a-citation-goes-to-one-act). The list has these acts only, with the number of
   * each as the Official Journal writes it. The titles are Cellar's.
   */
  @Test
  void listsOnlyTheActsThatANumberNames() throws UnsupportedEncodingException {
    when(searches.numbered("2015/98"))
        .thenReturn(Optional.of(List.of(barleyRegulation(), fisheriesRegulation())));

    var result = find("2015/98");

    assertThat(result).hasStatusOk();
    var page = page(result);
    var acts = page.select("main ol.matches > li");
    assertThat(acts.select("a").eachAttr("href"))
        .containsExactly("/eli/reg/1998/2015/eng", "/eli/reg_del/2015/98/eng");
    assertThat(acts.select(".number").eachText()).containsExactly("2015/98", "2015/98");
    assertThat(acts.getFirst().select(".title").text()).isEqualTo(barleyRegulation().title());
    assertThat(page.select("main a[rel=next]")).isEmpty();
    assertThat(page.select("main input[name=q]").attr("value")).isEqualTo("2015/98");
    verify(searches, never()).matching(any());
    verify(lookups, never()).lookUp(any(ActIdentifier.class));
  }

  @Test
  void saysThatNoActHasANumberThatNoActHas() throws UnsupportedEncodingException {
    when(searches.numbered("2015/1999")).thenReturn(Optional.of(List.of()));

    var result = find("2015/1999");

    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(page(result).select("main p.answer").text())
        .isEqualTo("No act matches what you typed.");
    verify(searches, never()).matching(any());
  }

  /** The number of an act in a list of words is the number as the Official Journal writes it. */
  @Test
  void listsTheActsWhoseTitleMatchesWords() throws UnsupportedEncodingException {
    when(searches.matching(any()))
        .thenReturn(new Searches.Found(List.of(regulation(), barleyRegulation()), true));

    var page = page(find("aviation security"));

    var acts = page.select("main ol.matches > li");
    assertThat(acts.select(".number").eachText()).containsExactly("185/2010", "2015/98");
    assertThat(page.select("main a[rel=next]").attr("href"))
        .isEqualTo("/?q=aviation%20security&page=2");
  }

  @Test
  void asksTheSearchForThePageOfMatches() {
    when(searches.matching(any())).thenReturn(new Searches.Found(List.of(decision()), false));

    assertThat(mvc.get().uri("/").param("q", "aviation").param("page", "2")).hasStatusOk();

    verify(searches)
        .matching(
            Searches.Query.of("aviation", Searches.Kind.ALL, FindController.PAGE_SIZE, 20)
                .orElseThrow());
  }

  @ParameterizedTest
  @ValueSource(strings = {"abc", "0", "-3", ""})
  void readsAPageThatIsNoPageAsTheFirstPage(String page) {
    when(searches.matching(any())).thenReturn(new Searches.Found(List.of(decision()), false));

    var result = mvc.get().uri("/").param("q", "aviation").param("page", page).exchange();

    assertThat(result).hasStatusOk().hasContentType("text/html;charset=UTF-8");
    verify(searches)
        .matching(Searches.Query.of("aviation", Searches.Kind.ALL, 0, 20).orElseThrow());
  }

  @ParameterizedTest
  @ValueSource(strings = {"2", "107374183", "2147483647", "99999999999999999999"})
  void saysThatTheListHasNoSuchPage(String page) throws UnsupportedEncodingException {
    var result = mvc.get().uri("/").param("q", "aviation").param("page", page).exchange();

    assertThat(result).hasStatus(HttpStatus.NOT_FOUND).hasContentType("text/html;charset=UTF-8");
    var answer = page(result).select("main p.answer");
    assertThat(answer.text())
        .isEqualTo("The list has no page with this number. Go to the first page.");
    assertThat(answer.select("a").attr("href")).isEqualTo("/?q=aviation");
  }

  /** The text of the list has no identifier of the data: no CELEX number, no ELI. */
  @Test
  void listsNoIdentifierOfTheData() throws UnsupportedEncodingException {
    when(searches.matching(any()))
        .thenReturn(new Searches.Found(List.of(regulation(), decision()), false));

    var text = page(find("aviation")).select("main").text();

    assertThat(text).doesNotContain("32010R0185", "32010D0185", "reg/2010/185", "dec/2010/185");
  }

  @Test
  void saysThatNoActWasFoundAndKeepsWhatTheReaderTyped() throws UnsupportedEncodingException {
    var result = find("unknown words");

    assertThat(result).hasStatus(HttpStatus.NOT_FOUND).hasContentType("text/html;charset=UTF-8");
    var page = page(result);
    assertThat(page.select("main input[name=q]").attr("value")).isEqualTo("unknown words");
    assertThat(page.select("main p.answer").text()).isEqualTo("No act matches what you typed.");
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
        .isEqualTo("The Publications Office did not answer in time. Try again.");
    assertThat(page.select("main input[name=q]").attr("value")).isEqualTo("32026R0449");
    assertThat(page.select("meta[http-equiv=refresh], script[src*=find]")).isEmpty();
  }

  @Test
  void saysThatThePublicationsOfficeGaveAnError() throws UnsupportedEncodingException {
    when(lookups.lookUp(new ActIdentifier("32026R0449")))
        .thenReturn(
            CompletableFuture.failedFuture(
                new CellarException(
                    "Cellar's data for 32026R0449",
                    new HttpServerErrorException(HttpStatus.BAD_GATEWAY))));

    var result = find("32026R0449");

    assertThat(result).hasStatus(HttpStatus.BAD_GATEWAY);
    assertThat(page(result).select("main p.answer").text())
        .isEqualTo("The Publications Office gave an error. Try again later.");
  }

  /** As the judgment 62014CJ0362 failed: Cellar's data has several titles in English. */
  @Test
  void saysThatTheViewerCannotReadTheData() throws UnsupportedEncodingException {
    when(lookups.lookUp(new ActIdentifier("32026R0449")))
        .thenReturn(
            CompletableFuture.failedFuture(
                new CellarException(
                    "Cellar's data for 32026R0449: several titles in ENG",
                    new IllegalArgumentException("several titles in ENG"))));

    var result = find("32026R0449");

    assertThat(result).hasStatus(HttpStatus.BAD_GATEWAY);
    assertThat(page(result).select("main p.answer").text())
        .isEqualTo("The viewer cannot read the data of the Publications Office for this act.");
  }

  @ParameterizedTest
  @ValueSource(strings = {"62014CJ0362", "52020PC0825", "CELEX:62014CJ0362"})
  void saysThatTheViewerDoesNotCoverTheDocument(String typed) throws UnsupportedEncodingException {
    var result = find(typed);

    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    var answer = page(result).select("main p.answer");
    assertThat(answer.text())
        .startsWith(
            "The viewer shows only regulations, directives and decisions. Read this document on"
                + " EUR-Lex");
    assertThat(answer.select("a").attr("href")).startsWith("https://eur-lex.europa.eu/");
    verify(lookups, never()).lookUp(any(ActIdentifier.class));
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
    assertThat(answer.text()).contains("The viewer has no page for this act. Read the act on");
    var link = answer.select("a");
    assertThat(link.eachAttr("href"))
        .containsExactly("https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:32015R1998");
    assertThat(link.getFirst().ownText()).isEqualTo("EUR-Lex");
  }

  @Test
  void hasNoFilterByKindAndKeepsNoSearch() {
    when(searches.matching(any()))
        .thenReturn(new Searches.Found(List.of(regulation(), decision()), false));

    var result = mvc.get().uri("/").param("q", "aviation").param("type", "regulation").exchange();

    assertThat(result).hasStatusOk().doesNotContainHeader("Set-Cookie");
    verify(searches)
        .matching(Searches.Query.of("aviation", Searches.Kind.ALL, 0, 20).orElseThrow());
  }

  @ParameterizedTest
  @ValueSource(strings = {"/lookup?q=32015R1998", "/lookup/events?q=32015R1998"})
  void hasNoLookupPage(String address) {
    assertThat(mvc.get().uri(address)).hasStatus(HttpStatus.NOT_FOUND);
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

  private static Searches.Match gdpr() {
    return new Searches.Match(
        GDPR,
        new Eli("reg/2016/679"),
        new ResourceType("REG"),
        "Regulation (EU) 2016/679 of the European Parliament and of the Council of 27 April 2016",
        true,
        List.of());
  }

  private static Searches.Match barleyRegulation() {
    return new Searches.Match(
        new ActIdentifier("31998R2015"),
        new Eli("reg/1998/2015"),
        new ResourceType("REG"),
        "Commission Regulation (EC) No 2015/98 of 22 September 1998 amending Regulation (EC) No"
            + " 1667/98 increasing to 108 187 tonnes the quantity of barley held by the Swedish"
            + " intervention agency for which a standing invitation to tender for export has been"
            + " opened",
        false,
        List.of());
  }

  private static Searches.Match fisheriesRegulation() {
    return new Searches.Match(
        new ActIdentifier("32015R0098"),
        new Eli("reg_del/2015/98"),
        new ResourceType("REG_DEL"),
        "Commission Delegated Regulation (EU) 2015/98 of 18 November 2014 on the implementation of"
            + " the Union's international obligations",
        true,
        List.of());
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
