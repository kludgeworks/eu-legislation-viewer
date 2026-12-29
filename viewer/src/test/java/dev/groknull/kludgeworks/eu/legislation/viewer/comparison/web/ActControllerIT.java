// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.broadcast.Broadcast;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Lookups;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.PreparationChanged;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPages;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPages.Selection;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Failure;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalImages;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.OpenStreams;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Tests what HTTP alone shows of the page of an act, with {@code @WebMvcTest} and the modules
 * mocked: which text each form of the address opens, the answers 404 and 503, the stream of a page
 * that waits for its texts, and the redirect after Try again. The act is the act of {@link
 * OneActCellar}. {@code TheActApplicationIT} tests the page on its real texts.
 */
@Kind.ControllerIT(ActController.class)
@Import(OpenStreams.class)
class ActControllerIT {
  private static final String ACT = "/eli/reg_impl/2015/1998/eng";
  private static final ActIdentifier AMENDMENT = new ActIdentifier("32026R0449");
  private static final String AFTER = ACT + "/after/32026R0449";
  private static final Duration WAIT = Duration.ofSeconds(5);

  @Autowired MockMvcTester mvc;
  @Autowired ApplicationEventPublisher events;
  @MockitoBean Lookups lookups;
  @MockitoBean ActPages pages;
  @MockitoBean Texts texts;
  @MockitoBean LegalImages images;

  @BeforeEach
  void act() {
    when(lookups.lookUp(OneActCellar.ELI))
        .thenReturn(CompletableFuture.completedFuture(Optional.of(OneActCellar.ACT)));
    when(pages.open(any(), any(), any(), any())).thenReturn(page(new ActPage.NoText()));
    when(pages.amends(any(), eq(AMENDMENT))).thenReturn(true);
    when(pages.lists(any(), eq(AMENDMENT))).thenReturn(true);
    when(pages.lists(any(), eq(OneActCellar.CELEX))).thenReturn(true);
  }

  static Stream<Arguments> eachFormOfTheAddressOpensItsText() {
    return Stream.of(
        arguments(ACT, new Selection.Last()),
        arguments(ACT + "/adopted", new Selection.Adopted()),
        arguments(AFTER, new Selection.After(AMENDMENT)));
  }

  @ParameterizedTest
  @MethodSource
  void eachFormOfTheAddressOpensItsText(String address, Selection selection) {
    assertThat(get(address)).hasStatusOk().hasContentType("text/html;charset=UTF-8");

    verify(pages).open(OneActCellar.CELEX, Language.ENG, selection, null);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/eli/reg_impl",
        "/eli/reg_impl/2015/1998/xxx",
        AFTER + "?with=ABC",
        ACT + "?changes=shown",
        // The pages answer that 2026/449 is an amending act of the page, and 32099R0001 is not.
        ACT + "/after/32099R0001",
        AFTER + "?with=32099R0001",
        AFTER + "/changes/"
      })
  void answersNotFoundForAnAddressWithNoPage(String address) {
    assertThat(get(address)).hasStatus(HttpStatus.NOT_FOUND);
  }

  @Test
  void answersNotFoundForAnActThatNoOneHas() {
    when(lookups.lookUp(OneActCellar.ELI))
        .thenReturn(CompletableFuture.completedFuture(Optional.empty()));

    assertThat(get(ACT)).hasStatus(HttpStatus.NOT_FOUND);
  }

  /** The address forms of the pages before The act: with a day, the history and the comparison. */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "/eli/reg_impl/2015/1998/2026-10-01/eng",
        ACT + "/history",
        ACT + "/compare?from=2026-03-22&to=2026-10-01"
      })
  void answersNotFoundWithItsOwnWordsForAnAddressOfAGoneForm(String address)
      throws UnsupportedEncodingException {
    var result = get(address);

    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(Jsoup.parse(result.getResponse().getContentAsString()).select("main p").text())
        .startsWith("The viewer does not use this form of address.");
    verifyNoInteractions(lookups);
  }

  @Test
  void answersServiceUnavailableWhenThePublicationsOfficeDidNotAnswer() {
    when(lookups.lookUp(OneActCellar.ELI))
        .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Read timed out")));

    assertThat(get(AFTER))
        .hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
        .hasHeader(HttpHeaders.RETRY_AFTER, "2");
  }

  @Test
  void streamsTheProgressOfAPageThatWaitsUntilItsTextsAreSettled() throws Exception {
    var preparing = preparation(version -> new Text.Waiting(0));
    when(pages.open(any(), any(), any(), any())).thenReturn(page(new ActPage.Preparing(preparing)));

    var stream =
        mvc.get().uri(URI.create(AFTER)).accept(MediaType.TEXT_EVENT_STREAM).asyncExchange();

    assertThat(stream.getResponse().getContentType()).startsWith("text/event-stream");
    assertThat(stream.getResponse().getContentAsString())
        .startsWith("data: ")
        .doesNotContain("event:settled");

    when(pages.open(any(), any(), any(), any())).thenReturn(page(new ActPage.NoText()));
    events.publishEvent(new Broadcast<>(new PreparationChanged(OneActCellar.CELEX, Language.ENG)));

    assertThat(stream.getResponse().getContentAsString())
        .matches("data: [^\\n]* texts are ready\\.\n\nevent:settled\ndata: ?\n\n");
  }

  @Test
  void triesAgainTheTextsThatFailedAndSendsTheReaderBackToThePage() {
    when(texts.preparation(OneActCellar.ACT, Language.ENG))
        .thenReturn(preparation(version -> new Text.Failed(Failure.ERROR, null)));

    assertThat(mvc.post().uri(URI.create(AFTER)).exchange(WAIT))
        .hasStatus(HttpStatus.SEE_OTHER)
        .hasHeader(HttpHeaders.LOCATION, AFTER);
    verify(texts).retry(OneActCellar.ACT, Language.ENG);
  }

  @Test
  void doesNotTryAgainTextsThatAreNotRetryable() {
    when(texts.preparation(OneActCellar.ACT, Language.ENG))
        .thenReturn(preparation(version -> new Text.Waiting(0)));

    assertThat(mvc.post().uri(URI.create(AFTER)).exchange(WAIT)).hasStatus(HttpStatus.SEE_OTHER);
    verify(texts, never()).retry(any(), any());
  }

  private MvcTestResult get(String address) {
    return mvc.get().uri(URI.create(address)).accept(MediaType.TEXT_HTML).exchange(WAIT);
  }

  private static Preparation preparation(Function<Version, Text> each) {
    var statuses = new LinkedHashMap<Version, Text>();
    OneActCellar.ACT
        .timeline()
        .versions()
        .forEach(version -> statuses.put(version, each.apply(version)));
    return new Preparation(
        OneActCellar.CELEX, Language.ENG, Instant.EPOCH, null, statuses, List.of(), 0);
  }

  /** A page of the act with 2026/449 as its only amending act. */
  private static ActPage page(ActPage.Texts texts) {
    var eurLex = URI.create("https://eur-lex.europa.eu/eli/reg_impl/2015/1998/oj");
    var adopted =
        new ActPage.ActLine(
            new ActPage.Reference(OneActCellar.CELEX, "2015/1998", eurLex),
            null,
            true,
            null,
            List.of(),
            null,
            false);
    var amending =
        new ActPage.ActLine(
            new ActPage.Reference(AMENDMENT, "2026/449", eurLex),
            null,
            false,
            null,
            List.of(),
            null,
            true);
    return new ActPage(
        OneActCellar.CELEX,
        Language.ENG,
        "A title",
        eurLex,
        amending,
        null,
        texts,
        List.of(),
        List.of(),
        List.of(),
        List.of(adopted, amending),
        List.of(),
        Set.of(Language.ENG));
  }
}
