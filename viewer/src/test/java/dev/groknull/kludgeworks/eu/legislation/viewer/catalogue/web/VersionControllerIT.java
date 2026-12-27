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
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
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
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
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
 * Tests the controller of the version page alone, with {@code @WebMvcTest} and the modules mocked.
 * The tests check where its addresses lead and what it refuses. The act is the act of {@link
 * OneActCellar}, with nothing of it prepared yet. The tests also check the frame of the page: its
 * theme and assets. {@code VersionPagesIT} tests the pages as the whole app builds them.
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
  void saysTheActDidntExistYetOnADayBeforeItWasAdopted() {
    var page =
        page(mvc.get().uri("/eli/reg_impl/2015/1998/2000-01-01/eng").accept(MediaType.TEXT_HTML));
    assertThat(page.title()).isEqualTo("2015/1998 · the law on 1 Jan 2000");
    assertThat(page.select(".reading-card .asked").text()).isEqualTo("1 January 2000");
    assertThat(page.select("#failure").text())
        .isEqualTo("2015/1998 was not in the law on 1 January 2000");
    assertThat(page.select(".failure-panel .choices a").eachText())
        .containsExactly(
            "Read it as it first came into force",
            "The act in the Official Journal ↗ (opens EUR-Lex)");
  }

  @Test
  void findsNoPageInALanguageTheEuDoesntHave() {
    assertThat(mvc.get().uri("/eli/reg_impl/2015/1998/2026-03-22/xxx").accept(MediaType.TEXT_HTML))
        .hasStatus(HttpStatus.NOT_FOUND);
  }

  @Test
  void showsMissingVersionWhenVersionLacksTheLanguage() {
    var doc =
        page(mvc.get().uri("/eli/reg_impl/2015/1998/2026-03-22/deu").accept(MediaType.TEXT_HTML));
    assertThat(doc.select(".failure-panel h2").text()).contains("Not available in German");
    assertThat(doc.select(".failure-panel a").eachText()).contains("Read it in English");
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
    assertThat(history.select(".provision-head b").text()).isEqualTo("History of the title");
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

  /**
   * 545/2007, version of 1 August 2008: Cellar lists no act that it integrates. Its text lists
   * 749/2008, and the text of 1 January 2008 does not.
   */
  @Test
  void namesTheActsThatTheTextListsFirstWhenCellarListsNone() {
    var act = RecordedActs.act(new ActIdentifier("32007R0545"));
    when(acts.find(Objects.requireNonNull(act.eli()))).thenReturn(Optional.of(act));
    var ready = new LinkedHashMap<Version, Text>();
    for (var version : act.timeline().versions()) {
      var id = new TextId(ready.size() + 1L);
      ready.put(version, new Text.Ready(id));
      if (version.kind() != Version.Kind.ORIGINAL) {
        when(content.read(id))
            .thenReturn(Optional.of(LegalTexts.consolidated(act.id().celex(), version.date())));
      }
    }
    var settled = Instant.parse("2026-11-06T08:00:00Z");
    when(texts.prepare(any(), any()))
        .thenReturn(new Preparation(act.id(), Language.ENG, settled, settled, ready, List.of(), 0));

    var page = page(mvc.get().uri("/eli/reg/2007/545/2008-08-01/eng"));

    assertThat(page.select(".reading-card .maker").text()).contains("749/2008");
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
