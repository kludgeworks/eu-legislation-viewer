// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.BrusselsToday;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.HistoryService;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.LawService;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.ReadService;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Failure;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import jakarta.servlet.http.Cookie;
import java.io.UnsupportedEncodingException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Tests the controller of the version page alone, with {@code @WebMvcTest} and the modules mocked.
 * The tests check where its addresses lead and what it refuses. The act is the act of {@link
 * OneActCellar}, with nothing of it prepared unless a test says so. The tests also check the frame
 * of the page: its theme and assets. {@code CatalogueFlowsApplicationIT} tests the pages as the
 * whole app prepares them.
 */
@Kind.ControllerIT(VersionController.class)
@Import({
  ControllerTesting.class,
  HistoryService.class,
  LawService.class,
  ReadService.class,
  VersionControllerIT.OnTheFirstOfJune2021.class
})
class VersionControllerIT {
  private static final String PAGE = "/eli/reg_impl/2015/1998/2026-03-22/eng";

  @Autowired MockMvcTester mvc;
  @MockitoBean Acts acts;
  @MockitoBean Texts texts;
  @MockitoBean Content content;

  @BeforeEach
  void act() {
    when(acts.find(OneActCellar.ELI)).thenReturn(Optional.of(OneActCellar.ACT));
    when(texts.prepare(any(), any()))
        .thenAnswer(asked -> ControllerTesting.preparing(asked.getArgument(1)));
  }

  @Test
  void opensAnActThatHasAmendingActsOnItsHistory() {
    assertThat(mvc.get().uri("/eli/reg_impl/2015/1998/eng"))
        .hasStatus(HttpStatus.SEE_OTHER)
        .headers()
        .hasValue(HttpHeaders.LOCATION, "/eli/reg_impl/2015/1998/eng/history");
  }

  @Test
  void opensAnActThatNoActChangedOnTheLawOnToday() {
    var published = OneActCellar.with(List.of(OneActCellar.ACT.timeline().first()));
    when(acts.find(OneActCellar.ELI))
        .thenReturn(
            Optional.of(
                new Act(
                    published.id(),
                    published.eli(),
                    published.type(),
                    published.titles(),
                    published.dateOfDocument(),
                    published.inForce(),
                    published.endOfValidity(),
                    List.of(),
                    published.timeline(),
                    new ActDates(published.id(), published.dates().own(), Map.of()),
                    List.of(),
                    Map.of())));
    assertThat(mvc.get().uri("/eli/reg_impl/2015/1998/eng"))
        .hasStatus(HttpStatus.SEE_OTHER)
        .headers()
        .hasValue(HttpHeaders.LOCATION, "/eli/reg_impl/2015/1998/2021-06-01/eng");
  }

  @Test
  void opensAnActOnTheDateTheReaderAsks() {
    assertThat(mvc.get().uri("/eli/reg_impl/2015/1998/fra?on=2022-05-01"))
        .hasStatus(HttpStatus.SEE_OTHER)
        .headers()
        .hasValue(HttpHeaders.LOCATION, "/eli/reg_impl/2015/1998/2022-05-01/fra");
  }

  @Test
  void findsNoPageInALanguageTheEuDoesntHave() {
    assertThat(mvc.get().uri("/eli/reg_impl/2015/1998/2026-03-22/xxx").accept(MediaType.TEXT_HTML))
        .hasStatus(HttpStatus.NOT_FOUND);
  }

  @Test
  void findsNoHistoryOfAProvisionWhileTheTextIsNotBuilt() {
    assertThat(mvc.get().uri(PAGE + "/provision/anx").accept(MediaType.TEXT_HTML))
        .hasStatus(HttpStatus.NOT_FOUND);
  }

  @Test
  void showsTheHistoryOfADeletedProvisionThatTheTextKeepsAtItsOwnAddress() {
    built();

    var history =
        page(mvc.get().uri(PAGE + "/provision/deleted/anx/pnt_6.1.3").accept(MediaType.TEXT_HTML));
    assertThat(history.select(".provision-change").eachText())
        .singleElement()
        .asString()
        .startsWith("2019/103 deleted it.");
    assertThat(mvc.get().uri(PAGE + "/provision/anx/pnt_6.1.3").accept(MediaType.TEXT_HTML))
        .hasStatus(HttpStatus.NOT_FOUND);
  }

  @Test
  void showsTheHistoryOfTheTitle() {
    built();

    var history = page(mvc.get().uri(PAGE + "/provision/title").accept(MediaType.TEXT_HTML));
    assertThat(history.select(".provision-change").eachText())
        .singleElement()
        .asString()
        .startsWith("2019/103 changed it.");
  }

  /**
   * Makes each text of the act built, with the tags of a text that keeps point 6.1.3 of the annex,
   * deleted by 2019/103, has no live point 6.1.3, and tags its title with 2019/103.
   */
  private void built() {
    var deleting = new ActIdentifier("32019R0103");
    var text =
        new TextTags(
            List.of("anx", "anx/pnt_6", "anx/pnt_6.1", "anx/pnt_6.1.3"),
            Set.of("anx", "anx/pnt_6", "anx/pnt_6.1"),
            Map.of(),
            Map.of(deleting, Set.of("anx/pnt_6.1.3")),
            Set.of(deleting),
            Map.of(),
            Map.of(),
            Set.of(deleting));
    when(texts.preparation(any(), any()))
        .thenAnswer(asked -> ControllerTesting.preparing(asked.getArgument(1)));
    when(texts.tags(any()))
        .thenReturn(
            OneActCellar.ACT.timeline().versions().stream()
                .collect(Collectors.toMap(Function.identity(), _ -> text)));
  }

  @Test
  void triesAgainThenGoesBackToThePage() {
    assertThat(mvc.post().uri(PAGE))
        .hasStatus(HttpStatus.SEE_OTHER)
        .headers()
        .hasValue(HttpHeaders.LOCATION, PAGE);
    verify(texts).retry(OneActCellar.ACT, Language.ENG);
  }

  @Test
  void followsTheDeviceUntilTheReaderChoosesATheme() {
    assertThat(page(mvc.get().uri(PAGE)).root().child(0).attr("data-theme")).isEqualTo("system");
    var dark = page(mvc.get().uri(PAGE).cookie(new Cookie("theme", "dark")));
    assertThat(dark.root().child(0).attr("data-theme")).isEqualTo("dark");
    assertThat(dark.select("form.theme-switch [aria-pressed=true]"))
        .extracting(button -> button.attr("value"))
        .containsExactly("dark");
  }

  @Test
  void linksItsStylesheetAndScriptsByTheirContent() {
    var assets =
        page(mvc.get().uri(PAGE)).head().select("link[rel=stylesheet], script[src]").stream()
            .map(asset -> asset.hasAttr("src") ? asset.attr("src") : asset.attr("href"))
            .toList();
    assertThat(assets)
        .hasSize(56)
        .allSatisfy(asset -> {
          assertThat(asset).matches(".*-[0-9a-f]{32}\\.(css|js)");
          assertThat(mvc.get().uri(asset)).hasStatusOk();
        });
  }

  @Test
  void givesAScriptThatAnotherScriptImportsItsAddressWithTheHash() {
    var imports = page(mvc.get().uri(PAGE)).head().select("script[type=importmap]").html();

    assertThat(imports).containsPattern("\"/js/words\\.js\":\"/js/words-[0-9a-f]{32}\\.js\"");
  }

  @Test
  void showsWhyATextCouldntBeMadeInThePlaceOfTheText() {
    var made = new LinkedHashMap<Version, Text>();
    OneActCellar.ACT
        .timeline()
        .versions()
        .forEach(version -> made.put(version, new Text.Ready(new TextId(made.size() + 1L))));
    made.put(OneActCellar.ACT.timeline().first(), new Text.Failed(Failure.NO_FORMEX, null));
    var settled = Instant.parse("2026-11-06T09:00:00Z");
    when(texts.prepare(any(), any()))
        .thenAnswer(asked ->
            new Preparation(
                OneActCellar.CELEX, asked.getArgument(1), settled, settled, made, List.of(), 0));
    when(texts.tags(any())).thenReturn(Map.of());

    var page =
        page(mvc.get().uri("/eli/reg_impl/2015/1998/2015-11-30/eng").accept(MediaType.TEXT_HTML));

    assertThat(page.select("#text .failure-panel")).hasSize(1);
  }

  @Test
  void givesABoostedLinkTheWholePage() {
    when(texts.prepare(any(), any())).thenAnswer(asked -> settled(asked.getArgument(1)));
    when(texts.tags(any())).thenReturn(Map.of());

    var page =
        page(mvc.get().uri(PAGE).header("HX-Request", "true").header("HX-Boosted", "true"))
            .getElementById("page");
    assertThat(page).isNotNull();
    assertThat(page.select("header.act-head, #text")).hasSize(2);
  }

  /** Midnight in Brussels passes while the page is made. */
  @Nested
  class AtMidnight {
    @SuppressWarnings("NullAway.Init") // Spring sets the field.
    @TestBean(name = "firstOfJune2021", methodName = "atMidnight")
    Clock clock;

    @BeforeEach
    void settledAct() {
      when(texts.prepare(any(), any())).thenAnswer(asked -> settled(asked.getArgument(1)));
      when(texts.tags(any())).thenReturn(Map.of());
    }

    /** The page takes today one time, so the labels of its versions agree on the day. */
    @Test
    void labelsTheVersionsByTheDayThatThePageTook() {
      var card =
          page(mvc.get().uri("/eli/reg_impl/2015/1998/2021-03-15/eng").accept(MediaType.TEXT_HTML))
              .select(".reading-card")
              .text();

      assertThat(card).contains("next text").doesNotContain("current text");
    }

    /**
     * One second before midnight in Brussels on 14 March 2021 the first time, and one second after
     * midnight each later time.
     */
    static Clock atMidnight() {
      return new Clock() {
        private final AtomicInteger read = new AtomicInteger();

        @Override
        public Instant instant() {
          return read.getAndIncrement() == 0
              ? Instant.parse("2021-03-14T22:59:59Z")
              : Instant.parse("2021-03-14T23:00:01Z");
        }

        @Override
        public ZoneId getZone() {
          return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
          throw new UnsupportedOperationException();
        }
      };
    }
  }

  /** The act of {@link OneActCellar} in {@code language}, settled, with no text built. */
  private static Preparation settled(Language language) {
    var preparing = ControllerTesting.preparing(language);
    return new Preparation(
        preparing.act(),
        language,
        preparing.started(),
        Instant.parse("2026-11-06T09:00:00Z"),
        preparing.texts(),
        preparing.entries(),
        0);
  }

  private static Document page(MockMvcTester.MockMvcRequestBuilder request) {
    var result = request.exchange();
    assertThat(result).hasStatusOk();
    try {
      return Jsoup.parse(result.getResponse().getContentAsString());
    } catch (UnsupportedEncodingException e) {
      throw new IllegalStateException(e);
    }
  }

  /**
   * Sets today for the pages to 1 June 2021. On that day the consolidation of 15 March 2021
   * applies.
   */
  @TestConfiguration(proxyBeanMethods = false)
  @Import(BrusselsToday.class)
  static class OnTheFirstOfJune2021 {
    @Bean
    @SuppressWarnings("TimeZoneUsage") // a fixed stand-in for the app's Clock bean
    Clock firstOfJune2021() {
      return Clock.fixed(Instant.parse("2021-06-01T08:00:00Z"), ZoneOffset.UTC);
    }
  }
}
