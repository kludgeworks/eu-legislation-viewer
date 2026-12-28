// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.BrusselsToday;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CompareService;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.HistoryService;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.LawService;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Failure;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import jakarta.servlet.http.Cookie;
import java.io.UnsupportedEncodingException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Tests the controller of the compare page alone, with {@code @WebMvcTest} and the catalogue
 * mocked. The tests check where its addresses lead, what they refuse and what the slot of the
 * changes holds. The act is the act of {@link OneActCellar}, with nothing of it prepared unless a
 * test builds its texts. The tests also check the way back to the last search in the site bar.
 * {@code CatalogueFlowsApplicationIT} tests the page as the whole app prepares it. The comparison's
 * fragments of the page are the comparison module's, and its tests test them.
 */
@Kind.ControllerIT(CompareController.class)
@Import({
  ControllerTesting.class,
  HistoryService.class,
  LawService.class,
  CompareService.class,
  CompareControllerIT.OnTheSixthOfNovember2026.class
})
class CompareControllerIT {
  private static final String ACT = "/eli/reg_impl/2015/1998/";
  private static final String PAGE = ACT + "eng/compare?from=2026-03-22&to=2026-10-01";

  @Autowired MockMvcTester mvc;
  @MockitoBean Acts acts;
  @MockitoBean Texts texts;

  @BeforeEach
  void act() {
    when(acts.find(OneActCellar.ELI)).thenReturn(Optional.of(OneActCellar.ACT));
    when(texts.prepare(any(), any()))
        .thenAnswer(asked -> ControllerTesting.preparing(asked.getArgument(1)));
  }

  @Test
  void requiresBothDaysInOrder() {
    assertThat(mvc.get().uri(ACT + "eng/compare")).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(mvc.get().uri(ACT + "eng/compare?from=2021-06-01"))
        .hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(mvc.get().uri(ACT + "eng/compare?to=2026-12-01")).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(mvc.get().uri(ACT + "eng/compare?from=2026-12-01&to=2021-06-01"))
        .hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(
            mvc.get().uri(ACT + "eng/compare?from=2026-12-01&to=2021-06-01&occurrence=anx/pnt_1"))
        .hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(mvc.get().uri(ACT + "eng/compare?from=2026-10-01&to=2026-03-22&view=whole"))
        .hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(mvc.get().uri(ACT + "eng/compare?from=2021-06-01&to=2026-12-01")).hasStatusOk();
  }

  @Test
  void retryRequiresDaysInOrderAndKeepsThemAsGiven() {
    assertThat(mvc.post().uri(ACT + "eng/compare?from=2021-06-02"))
        .hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(mvc.post().uri(ACT + "eng/compare?from=2026-12-01&to=2021-06-02"))
        .hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(mvc.post().uri(ACT + "eng/compare?from=2021-06-02&to=2026-12-01"))
        .hasStatus(HttpStatus.SEE_OTHER)
        .headers()
        .hasValue(HttpHeaders.LOCATION, ACT + "eng/compare?from=2021-06-02&to=2026-12-01");
  }

  @Test
  void saysTheActDidntExistYetWhenFromIsBeforeItWasAdopted() throws UnsupportedEncodingException {
    var page = page(ACT + "eng/compare?from=2000-01-01&to=2026-10-01");
    assertThat(page.title()).isEqualTo("2015/1998 · 1 Jan 2000 → 1 Oct 2026");
    assertThat(page.select("day-picker input[type=date]").eachAttr("value"))
        .containsExactly("2000-01-01", "2026-10-01");
  }

  @Test
  void linksBackToTheLastSearchResultsFromTheSiteBar() throws UnsupportedEncodingException {
    var result =
        mvc.get()
            .uri(PAGE)
            .cookie(new Cookie("search", "q=aviation+security&type=regulation"))
            .exchange();
    assertThat(result).hasStatusOk();
    var page = Jsoup.parse(result.getResponse().getContentAsString());

    var back = Objects.requireNonNull(page.selectFirst("nav.site-bar a.results"));
    assertThat(back.text()).isEqualTo("‹ Results for “aviation security”");
    assertThat(back.attr("href")).isEqualTo("/?q=aviation%20security&type=regulation");
    assertThat(page.select("nav.site-bar form.find input[name=q]")).hasSize(1);
  }

  @Test
  void passesTheViewAndTheDaysOnToItsSlot() throws UnsupportedEncodingException {
    built();

    assertThat(slot(PAGE + "&view=whole").attr("hx-get"))
        .isEqualTo(ACT + "eng/compare/differences?from=2026-03-22&to=2026-10-01&view=whole");
    // A day that is not the first day of its version goes to the slot beside that first day.
    assertThat(slot(ACT + "eng/compare?from=2026-03-22&to=2026-10-05").attr("hx-get"))
        .isEqualTo(ACT + "eng/compare/differences?from=2026-03-22&to=2026-10-01&toDay=2026-10-05");
  }

  @Test
  void loadsTheWordingOfOneProvisionOnTheTwoDays() throws UnsupportedEncodingException {
    built();

    var page = page(PAGE + "&occurrence=anx");
    assertThat(Objects.requireNonNull(page.getElementById("text")).attr("hx-get"))
        .isEqualTo(ACT + "eng/compare/place?from=2026-03-22&to=2026-10-01&eId=anx&sides=true");
    assertThat(page.select("#compare-head").text()).endsWith("of 2015/1998 on two days");
    assertThat(page.select("day-picker input[name=occurrence]").attr("value")).isEqualTo("anx");
    assertThat(page.select("section.period a[data-view=differences]").attr("href")).isEqualTo(PAGE);
  }

  @Test
  void showsWhyAVersionCantBeComparedInPlaceOfTheChanges() throws UnsupportedEncodingException {
    built(OneActCellar.ACT.timeline().first());

    var text = slot(ACT + "eng/compare?from=2015-11-30&to=2021-03-15");
    assertThat(text.select(".failure-panel")).hasSize(1);
    assertThat(text.hasAttr("hx-get")).isFalse();
  }

  @Test
  void saysThatTheWordingIsTheSameWhereTheTwoDaysHaveOneText() throws UnsupportedEncodingException {
    built();

    var same = page(ACT + "eng/compare?from=2026-10-01&to=2026-10-09");
    assertThat(same.select(".same-version p").eachText())
        .first()
        .isEqualTo("The wording is the same on the two days.");
    assertThat(same.select(".same-version a").eachAttr("href"))
        .containsExactly(ACT + "2026-10-09/eng");
  }

  private Document page(String uri) throws UnsupportedEncodingException {
    var result = mvc.get().uri(uri).accept(MediaType.TEXT_HTML).exchange();
    assertThat(result).hasStatusOk();
    return Jsoup.parse(result.getResponse().getContentAsString());
  }

  private Element slot(String uri) throws UnsupportedEncodingException {
    return Objects.requireNonNull(page(uri).getElementById("text"));
  }

  /**
   * Makes each text of the act built, so that the page has the slot of the changes. The text of
   * each version in {@code failed} has no Formex.
   */
  private void built(Version... failed) {
    var ready = new LinkedHashMap<Version, Text>();
    OneActCellar.ACT
        .timeline()
        .versions()
        .forEach(version -> ready.put(version, new Text.Ready(new TextId(ready.size() + 1L))));
    for (var version : failed) {
      ready.put(version, new Text.Failed(Failure.NO_FORMEX, null));
    }
    var settled = Instant.parse("2026-11-06T08:00:00Z");
    when(texts.prepare(any(), any()))
        .thenAnswer(asked ->
            new Preparation(
                OneActCellar.CELEX, asked.getArgument(1), settled, settled, ready, List.of(), 0));
    when(texts.tags(any())).thenReturn(Map.of());
  }

  @TestConfiguration(proxyBeanMethods = false)
  @Import(BrusselsToday.class)
  static class OnTheSixthOfNovember2026 {
    @Bean
    @SuppressWarnings("TimeZoneUsage") // a fixed stand-in for the app's Clock bean
    Clock sixthOfNovember2026() {
      return Clock.fixed(Instant.parse("2026-11-06T08:00:00Z"), ZoneOffset.UTC);
    }
  }
}
