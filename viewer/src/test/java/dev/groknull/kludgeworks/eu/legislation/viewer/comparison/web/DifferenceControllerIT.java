// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.FragmentFixtures.built;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.FragmentFixtures.queued;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparisons;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.DifferVersion;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalImages;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Tests one difference of a comparison, and the differences at a place, alone, with
 * {@code @WebMvcTest} and the modules mocked: what they show and refuse, and their entity tag. The
 * act is the act of {@link OneActCellar}. The difference and the outline are those of the sample
 * texts ({@link FragmentFixtures#sample}). {@code DifferencesPagesIT} tests the fragments as the
 * whole app works them out.
 */
@Kind.ControllerIT(DifferenceController.class)
@Import(FragmentFixtures.Pages.class)
class DifferenceControllerIT {
  private static final String ACT = "/eli/reg_impl/2015/1998/";
  private static final String DIFFERENCE =
      ACT + "eng/compare/difference?from=2026-03-22&to=2026-10-01&eId=art_1";
  private static final String ONE = ACT + "eng/compare/difference?from=2026-03-22&to=2026-10-01";
  private static final String PLACE =
      ACT + "eng/compare/place?from=2026-03-22&to=2026-10-01&eId=art_1&eId=art_2";

  @Autowired MockMvcTester mvc;
  @MockitoBean Acts acts;
  @MockitoBean Texts texts;
  @MockitoBean Comparisons comparisons;
  @MockitoBean Attributions attributions;
  @MockitoBean Content content;
  @MockitoBean LegalImages images;

  @BeforeEach
  void act() {
    when(acts.find(OneActCellar.ELI)).thenReturn(Optional.of(OneActCellar.ACT));
    when(texts.preparation(any(), any())).thenAnswer(asked -> queued(asked.getArgument(1)));
    when(images.of(any(), any())).thenReturn(LegalImages.none());
  }

  @Test
  void answersABrowserThatHasADifferenceWithoutComparing() {
    when(texts.preparation(any(), any())).thenAnswer(asked -> built(asked.getArgument(1)));
    var etag = "W/\"2026.11.5-1-2-" + DifferVersion.value() + "\"";

    var result = mvc.get().uri(DIFFERENCE).header(HttpHeaders.IF_NONE_MATCH, etag).exchange();

    assertThat(result).hasStatus(HttpStatus.NOT_MODIFIED);
    assertThat(result)
        .headers()
        .hasValue(HttpHeaders.ETAG, etag)
        .hasValue(HttpHeaders.CACHE_CONTROL, "no-cache");
    verify(comparisons, never()).difference(any(), any(), any());
  }

  @Test
  void comparesAgainForABrowserThatHasADifferenceOfOtherTexts() {
    when(texts.preparation(any(), any())).thenAnswer(asked -> built(asked.getArgument(1)));

    // The text at To was replaced: the browser has the difference with the text before it.
    var stale = "W/\"2026.11.5-1-7-" + DifferVersion.value() + "\"";
    mvc.get().uri(DIFFERENCE).header(HttpHeaders.IF_NONE_MATCH, stale).exchange();

    verify(comparisons).difference(new TextId(1), new TextId(2), new DifferenceId(false, "art_1"));
  }

  @Test
  void asksForEachOfTwoDifferencesAtOneEIdByItsOwnIdentity() {
    // As from 15 November 2015 to 1 January 2026: the later text keeps point 6.1.3, which
    // 2019/103 deleted, and has the point 6.1.3 that 2022/1174 inserted.
    when(texts.preparation(any(), any())).thenAnswer(asked -> built(asked.getArgument(1)));
    var page =
        CompareAddress.ofFragment(
            ACT + "eng/compare/differences",
            LocalDate.of(2026, 3, 22),
            LocalDate.of(2026, 10, 1),
            null,
            null);

    mvc.get().uri(URI.create(page.difference("anx/pnt_6.1.3", true))).exchange();
    mvc.get().uri(URI.create(page.difference("anx/pnt_6.1.3", false))).exchange();

    verify(comparisons)
        .difference(new TextId(1), new TextId(2), new DifferenceId(true, "anx/pnt_6.1.3"));
    verify(comparisons)
        .difference(new TextId(1), new TextId(2), new DifferenceId(false, "anx/pnt_6.1.3"));
  }

  @Test
  void saysThatAPlaceIsTheSameInBothTexts() throws UnsupportedEncodingException {
    when(texts.preparation(any(), any())).thenAnswer(asked -> built(asked.getArgument(1)));
    when(comparisons.between(new TextId(1), new TextId(2)))
        .thenReturn(
            Optional.of(new Comparison(new TextId(1), new TextId(2), List.of(), List.of(), null)));

    var result = mvc.get().uri(PLACE).exchange();

    assertThat(result).hasStatusOk();
    assertThat(Jsoup.parse(result.getResponse().getContentAsString()).select("p.hint").text())
        .isEqualTo("The text before this act and the text with it have the same wording here.");
  }

  @Test
  void answersAnAmendingActWordingRequestWithTheLastTextOfItsChanges() {
    when(texts.preparation(any(), any())).thenAnswer(asked -> built(asked.getArgument(1)));
    var timeline = OneActCellar.ACT.timeline().versions();
    var first = timeline.get(3);
    var later = timeline.get(4);
    when(attributions.of(eq(OneActCellar.ACT), any(), eq(first), eq(later), isNull()))
        .thenAnswer(
            asked -> FragmentFixtures.changedBy2026_449(asked.getArgument(1), first, later));
    var url = ACT + "eng/compare/place?from=2021-12-31&to=2026-03-22&act=32026R0449&eId=art_1";
    var etag = "W/\"2026.11.5-9-2-" + DifferVersion.value() + "\"";

    var result = mvc.get().uri(url).header(HttpHeaders.IF_NONE_MATCH, etag).exchange();

    assertThat(result).hasStatus(HttpStatus.NOT_MODIFIED);
    verify(comparisons, never()).between(any(), any());
  }

  @Test
  void servesOneDifferenceFromItsOwnAddress() throws UnsupportedEncodingException {
    when(texts.preparation(any(), any())).thenAnswer(asked -> built(asked.getArgument(1)));
    when(comparisons.difference(eq(new TextId(1)), eq(new TextId(2)), any()))
        .thenAnswer(asked -> FragmentFixtures.sampleDifference(asked.<DifferenceId>getArgument(2)));

    var result = mvc.get().uri(ONE + "&eId=anx/pnt_8.1.2.3/pnt_c").exchange();

    assertThat(result).hasStatusOk();
    var c =
        Objects.requireNonNull(
            Jsoup.parse(result.getResponse().getContentAsString())
                .getElementById("anx/pnt_8.1.2.3/pnt_c"));
    assertThat(c.select("ins.diff").text())
        .isEqualTo(
            "applied in accordance with Attachment 6-J to the Annex to Implementing Decision"
                + " C(2015) 8005");
    // An occurrence with no difference, and rows of a table it does not have, are not found.
    assertThat(mvc.get().uri(ONE + "&eId=art_1")).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(mvc.get().uri(ONE + "&eId=anx/pnt_8.1.2.3/pnt_c&table=0&rows=0-3"))
        .hasStatus(HttpStatus.NOT_FOUND);
  }

  @Test
  void servesTheOutlineOfAnOccurrenceWithLinksToItsPlacesInRead()
      throws UnsupportedEncodingException {
    when(texts.preparation(any(), any())).thenAnswer(asked -> built(asked.getArgument(1)));
    when(content.outline(new TextId(2))).thenReturn(Optional.of(FragmentFixtures.outline()));

    var result = mvc.get().uri(ONE + "&eId=anx&outline=true").exchange();

    assertThat(result).hasStatusOk();
    var links =
        Jsoup.parse(result.getResponse().getContentAsString())
            .select("ul.annex-outline a")
            .eachAttr("href");
    assertThat(links).isNotEmpty().allMatch(href -> href.startsWith(ACT + "2026-10-01/eng#anx"));
    assertThat(mvc.get().uri(ONE + "&eId=no_such_occurrence&outline=true"))
        .hasStatus(HttpStatus.NOT_FOUND);
  }

  @Test
  void findsNoPlaceWhileTheTextsAreNotBuilt() {
    assertThat(mvc.get().uri(PLACE).accept(MediaType.TEXT_HTML)).hasStatus(HttpStatus.NOT_FOUND);
  }
}
