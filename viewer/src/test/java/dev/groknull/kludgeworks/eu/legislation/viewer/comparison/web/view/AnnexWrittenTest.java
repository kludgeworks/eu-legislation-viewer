// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.AnnexComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.DifferenceViews;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

/** Tests the box of an annex inserted whole and its outline, on constructed entries. */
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
  void anEntryWithEntriesHasTheirListInIt() {
    var point = new Outline.Entry("anx_II/pnt_1", "point", "1.", "Scope", List.of());
    var outline =
        outline(List.of(new Outline.Entry("anx_II", "annex", "ANNEX II", "", List.of(point))));

    var inner = outline.expectFirst("ul.annex-outline > li > ul.annex-outline > li > a");
    assertThat(inner.text()).isEqualTo("1. Scope");
    assertThat(inner.attr("href")).isEqualTo(PAGE.read("anx_II/pnt_1"));
  }

  @Test
  void theBoxLoadsTheOutlineAndTheAnnexFromItsTwoButtons() {
    var shown = DifferencesView.Shown.alone(ComponentFixtures.annex());
    var box = Jsoup.parse(AnnexComponents.annexFold(WORDS, shown, PAGE));

    var buttons = box.select("div.annex-fold button[hx-target='next .fold-text']");
    assertThat(buttons.eachAttr("hx-get"))
        .containsExactly(PAGE.outline("anx_II"), shown.fragment(PAGE));
  }

  private static Document outline(List<Outline.Entry> entries) {
    return Jsoup.parse(DifferenceViews.annexOutline(WORDS, entries, PAGE));
  }
}
