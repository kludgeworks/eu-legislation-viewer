// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.DifferenceViews;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

/**
 * Tests the outline that the box of an annex inserted whole loads: on constructed entries for the
 * cases that no recorded text has, and on the outline of the annex of 2015/1998 of 1 October 2026.
 */
class AnnexWrittenTest {
  private static final Words WORDS = Words.in(Locale.UK);
  private static final CompareAddress PAGE =
      CompareAddress.ofFragment(
          "/eli/reg_impl/2015/1998/eng/compare/difference",
          LocalDate.of(2026, 3, 22),
          LocalDate.of(2026, 10, 1),
          null,
          null);

  @Test
  void anOutlineWithNoEntriesSaysSo() {
    var outline = outline(List.of());

    assertThat(outline.expectFirst("p.status").text()).isEqualTo(WORDS.text("annex.outline.none"));
    assertThat(outline.select("ul.annex-outline")).isEmpty();
  }

  @Test
  void anEntryWithNoEIdHasNoLink() {
    var outline = outline(List.of(new Outline.Entry("", "level", "", "Appendix", List.of())));

    assertThat(outline.expectFirst("ul.annex-outline > li").text()).isEqualTo("Appendix");
    assertThat(outline.select("a")).isEmpty();
  }

  @Test
  void theOutlineOfAnAnnexListsTheEntriesInAnEntryAndLinksEachToRead() {
    var outline = RecordedComparison.marchToOctober().outlineOf("anx");

    var inner = outline.select("ul.annex-outline > li > ul.annex-outline > li > a");
    assertThat(inner).isNotEmpty();
    assertThat(outline.select("ul.annex-outline a").eachAttr("href"))
        .allMatch(href -> href.startsWith("/eli/reg_impl/2015/1998/2026-10-01/eng#anx"));
  }

  private static Document outline(List<Outline.Entry> entries) {
    return Jsoup.parse(DifferenceViews.annexOutline(WORDS, entries, PAGE));
  }
}
