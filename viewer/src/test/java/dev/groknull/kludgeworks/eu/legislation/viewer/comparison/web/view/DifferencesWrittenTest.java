// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.DifferencesWrittenComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Passage;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Shown;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests how a difference and the Differences view are written, on constructed differences of
 * 2015/1998 between its consolidations of 22 March and 1 October 2026.
 */
class DifferencesWrittenTest {
  private static final Words WORDS = Words.in(Locale.UK);
  private static final String OCCURRENCES = "/eli/reg_impl/2015/1998/eng/compare/occurrences";
  private static final CompareAddress PAGE =
      CompareAddress.ofFragment(
          "/eli/reg_impl/2015/1998/eng/compare/differences",
          LocalDate.of(2026, 3, 22),
          LocalDate.of(2026, 10, 1),
          null,
          null);
  private static final ActIdentifier CORRIGENDUM = new ActIdentifier("32015R1998R(01)");
  private static final ActIdentifier A2026_449 = new ActIdentifier("32026R0449");

  @Test
  void aDifferenceIsCorrectedOnlyWhenCorrigendaAloneMadeIt() {
    assertThat(written(sidenote(List.of(CORRIGENDUM))).hasClass("corrected")).isTrue();
    assertThat(written(sidenote(List.of(CORRIGENDUM, A2026_449))).hasClass("corrected")).isFalse();
    assertThat(written(null).hasClass("corrected")).isFalse();
  }

  @Test
  void aDifferenceWithoutASidenoteHasOnlyItsNumberItsNameAndItsLabel() {
    var aside = written(null).expectFirst("aside.sidenote");

    assertThat(aside.children().eachAttr("class")).containsExactly("number", "named", "label");
    assertThat(aside.text()).isEqualTo("3 Point 8.1.2.3 Amended");
  }

  @Test
  void anAnnexInsertedWholeShowsItsBoxAndNotItsText() {
    var section =
        Jsoup.parse(
                DifferencesWrittenComponents.difference(
                    WORDS,
                    ComponentFixtures.alone(ComponentFixtures.annex()),
                    null,
                    PAGE,
                    text("Annex text")))
            .expectFirst("section.difference");

    assertThat(section.select("> div.annex-fold")).hasSize(1);
    assertThat(section.text()).doesNotContain("Annex text");
  }

  @Test
  void aFoldAsksForItsOccurrencesAtItsAddress() {
    var first = new Sibling("anx/pnt_8.1.2.2", "point", "8.1.2.2");
    var fold = new DifferencesView.Fold(Message.of("fold.show"), List.of(first, first));

    var details = view(fold).expectFirst("div.book > details.fold");
    assertThat(details.attr("hx-get")).isEqualTo("%s?%s", OCCURRENCES, fold.query());
  }

  @Test
  void aLeadIsAPassageOfItsOwn() {
    var lead = view(new DifferencesView.Lead(text("Opening words"))).expectFirst("div.book > *");

    assertThat(lead.tagName() + "." + lead.className()).isEqualTo("div.lead");
    assertThat(lead.text()).isEqualTo("Opening words");
  }

  @Test
  void aDeletedDifferenceIsWritten() {
    var deleted = ComponentFixtures.difference(Kind.DELETED, "Deleted words");
    var shown = new Shown(1, deleted, ComponentFixtures.label(deleted));

    var section = view(shown).expectFirst("div.book > section.difference[data-kind=deleted]");
    assertThat(section.id()).isEqualTo("difference-1");
    assertThat(section.text()).contains("Deleted words");
  }

  private static org.jsoup.nodes.Element written(@Nullable SidenoteView sidenote) {
    var changed = ComponentFixtures.difference(Kind.CHANGED, "Changed words");
    var shown = new Shown(3, changed, ComponentFixtures.label(changed));
    return Jsoup.parse(
            DifferencesWrittenComponents.difference(WORDS, shown, sidenote, PAGE, changed.shown()))
        .expectFirst("section.difference");
  }

  private static SidenoteView sidenote(List<ActIdentifier> acts) {
    return new SidenoteView(
        null,
        ComparisonServices.get(WhoMadeIt.class).withCorrection(Attribution.madeBy(acts)),
        List.of(),
        null,
        null);
  }

  private static Document view(Passage passage) {
    var view =
        new ComparedView(
            new DifferencesView(
                Message.of("differences.count").with("count", 1), List.of(passage), List.of(1)),
            new OutlineView(List.of()),
            Map.of(),
            SidenotePieces.of(List.of()),
            PAGE,
            ControlsView.views(PAGE, ComparisonView.DIFFERENCES),
            new ControlsView.Legend(false, false, false, null));
    return Jsoup.parse(DifferencesWrittenComponents.differences(WORDS, view, OCCURRENCES));
  }

  private static Element text(String words) {
    return new Element(
        "p", Map.of(), List.of(new Element("t", Map.of("v", words), List.of(), "")), "");
  }
}
