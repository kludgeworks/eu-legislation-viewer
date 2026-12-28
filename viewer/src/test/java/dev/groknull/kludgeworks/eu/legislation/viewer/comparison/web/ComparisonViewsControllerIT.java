// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.FragmentFixtures.built;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.FragmentFixtures.queued;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparisons;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalImages;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.util.Optional;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Tests the comparison's views alone, with {@code @WebMvcTest} and the modules mocked: what they
 * refuse, and what they show of the comparison of the sample texts ({@link
 * FragmentFixtures#sample}). The act is the act of {@link OneActCellar}, with none of its texts
 * built, unless a test builds them. {@code ComparisonFlowsApplicationIT} tests the views as the
 * whole app works them out.
 */
@Kind.ControllerIT(ComparisonViewsController.class)
@Import(FragmentFixtures.Pages.class)
class ComparisonViewsControllerIT {
  private static final String ACT = "/eli/reg_impl/2015/1998/";
  private static final String DIFFERENCES =
      ACT + "eng/compare/differences?from=2026-03-22&to=2026-10-01";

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
  void showsNoViewThereIsnt() {
    assertThat(mvc.get().uri(DIFFERENCES + "&view=sideways").accept(MediaType.TEXT_HTML))
        .hasStatus(HttpStatus.NOT_FOUND);
  }

  @Test
  void doesNotLimitTheComparisonToTheChangesOfOneAct() throws UnsupportedEncodingException {
    when(texts.preparation(any(), any())).thenAnswer(asked -> built(asked.getArgument(1)));
    when(attributions.of(eq(OneActCellar.ACT), any(), any(), any(), any()))
        .thenAnswer(asked ->
            FragmentFixtures.attributed(
                asked.getArgument(1), asked.getArgument(2), asked.getArgument(3)));

    // Compare has no act filter. An old address with an act shows the changes of all acts.
    var result =
        mvc.get().uri(DIFFERENCES + "&act=32026R0449").accept(MediaType.TEXT_HTML).exchange();

    assertThat(result).hasStatusOk();
    var differences = Jsoup.parse(result.getResponse().getContentAsString());
    assertThat(differences.select(".controls .only")).isEmpty();
    assertThat(differences.select(".controls b").text()).isEqualTo("6 provisions are different");
    assertThat(differences.select("section.difference.unknown")).isEmpty();
  }

  @Test
  void opensAFoldOfTheSynopsisWithARowForEachOfItsOccurrences()
      throws UnsupportedEncodingException {
    var fold =
        URI.create(
            ACT
                + "eng/compare/same?from=2026-03-22&to=2026-10-01"
                + "&first=anx%2Fpnt_1.0&last=anx%2Fpnt_8.1.2.1");
    assertThat(mvc.get().uri(fold).accept(MediaType.TEXT_HTML)).hasStatus(HttpStatus.NOT_FOUND);
    when(texts.preparation(any(), any())).thenAnswer(asked -> built(asked.getArgument(1)));
    var later = LegalTexts.stored("02015R1998-20261001");
    when(content.read(new TextId(2))).thenReturn(Optional.of(later));
    when(content.tags(new TextId(2))).thenReturn(Optional.of(LegalTexts.tagging(later)));

    var result = mvc.get().uri(fold).accept(MediaType.TEXT_HTML).exchange();

    assertThat(result).hasStatusOk();
    var rows = Jsoup.parseBodyFragment(result.getResponse().getContentAsString());
    // The occurrences of the run are in the order of the text, with those of an attachment.
    assertThat(rows.select(".ledger-row[data-kind=same] .provision").eachText())
        .startsWith("1.0", "1.0.1")
        .endsWith("8.1.2.1");
    var opened = rows.expectFirst(".ledger-row[data-kind=same]");
    assertThat(opened.select(".from").text()).isEqualTo(opened.select(".to").text()).isNotBlank();
    assertThat(opened.select(".history").text()).isNotBlank();
  }

  @Test
  void answersOnlyTheCanonicalAddressOfAComparison() {
    // With the texts built, the address alone gives the 404.
    when(texts.preparation(any(), any())).thenAnswer(asked -> built(asked.getArgument(1)));
    when(attributions.of(eq(OneActCellar.ACT), any(), any(), any(), any()))
        .thenAnswer(asked ->
            FragmentFixtures.attributed(
                asked.getArgument(1), asked.getArgument(2), asked.getArgument(3)));
    // Not the first day of a version
    assertThat(
            mvc.get()
                .uri(ACT + "eng/compare/differences?from=2026-04-01&to=2026-10-01")
                .accept(MediaType.TEXT_HTML))
        .hasStatus(HttpStatus.NOT_FOUND);
    // From after To
    assertThat(
            mvc.get()
                .uri(ACT + "eng/compare/differences?from=2026-10-01&to=2026-03-22")
                .accept(MediaType.TEXT_HTML))
        .hasStatus(HttpStatus.NOT_FOUND);
  }
}
