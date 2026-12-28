// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison.Side;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Comparing;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ComparisonViews;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Fold;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Lead;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Passage;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Shown;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBindings;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.jsoup.Jsoup;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests how the Differences view of {@link DifferencesView} shows the comparison of the
 * consolidations of 2015/1998 of 22 March and 1 October 2026. The differences are the points (c),
 * (e) and (g) of 8.1.2.3 and of 9.1.2.3, changed by 2026/449. The labels of the folds use the nums
 * as the converter writes them.
 */
class DifferencesViewTest {
  private static final Differ DIFFER = ComparisonServices.get(Differ.class);

  static final DifferencesView MARCH_TO_OCTOBER =
      ComponentFixtures.view(comparison("02015R1998-20260322", "02015R1998-20261001"));

  @Test
  void leadsEachOccurrencesDifferencesOnceWithEveryOtherOccurrenceFolded() {
    assertThat(MARCH_TO_OCTOBER.passages())
        .extracting(DifferencesViewTest::passage)
        .containsExactly(
            "Articles 1 to 3",
            "lead",
            "Points 1. to 8.1.2.2 (429 provisions)",
            "lead",
            "Points (a) and (b)",
            "1",
            "Point (d)",
            "2",
            "Point (f)",
            "3",
            "Points 8.1.2.4 to 9.1.2.2",
            "lead",
            "Points (a) and (b)",
            "4",
            "Point (d)",
            "5",
            "Point (f)",
            "6",
            "Point 9.1.2.4 to attachment 12-P");
    assertThat(text(MARCH_TO_OCTOBER.count())).isEqualTo("6 provisions are different");
    assertThat(MARCH_TO_OCTOBER.numbers()).containsExactly(1, 2, 3, 4, 5, 6);
  }

  @Test
  void namesTheOccurrenceOfEachDifferenceByItsKind() {
    assertThat(MARCH_TO_OCTOBER.passages())
        .filteredOn(Shown.class::isInstance)
        .map(Shown.class::cast)
        .first()
        .extracting(shown -> text(Objects.requireNonNull(shown.named())))
        .isEqualTo("Point 8.1.2.3(c)");
  }

  @Test
  void labelsWhatHappenedToEachDifference() {
    assertThat(MARCH_TO_OCTOBER.passages())
        .filteredOn(Shown.class::isInstance)
        .map(Shown.class::cast)
        .extracting(shown -> text(shown.label()))
        .containsExactly("Amended", "Amended", "Amended", "Amended", "Amended", "Amended");
  }

  @Test
  void saysWhyAFoldIsFolded() {
    var fold = new Fold(DifferencesView.fold(siblings("recital", "(1)", "(2)")), List.of());
    assertThat(text(fold.said())).isEqualTo("Recitals (1) and (2) — no differences");
  }

  @Test
  void asksForAFoldsOccurrencesByTheirEIds() {
    var fold =
        MARCH_TO_OCTOBER.passages().stream()
            .filter(Fold.class::isInstance)
            .map(Fold.class::cast)
            .filter(each -> text(each.label()).equals("Points (a) and (b)"))
            .findFirst()
            .orElseThrow();
    assertThat(fold.query())
        .isEqualTo("first=anx%2Fpnt_8.1.2.3%2Fpnt_a&last=anx%2Fpnt_8.1.2.3%2Fpnt_b");
  }

  @Test
  void namesAFoldByItsOccurrencesNums() {
    assertThat(
            fold(
                List.of(
                    new Sibling("art_2", "article", "Article 2"),
                    new Sibling("art_3", "article", "Article 3"),
                    new Sibling("art_4", "article", "Article 4"))))
        .isEqualTo("Articles 2 to 4");
    assertThat(fold(List.of(new Sibling("tis_I/cpt_II", "division", "CHAPTER II"))))
        .isEqualTo("Chapter II");
    assertThat(fold(siblings("paragraph", "2.", "3."))).isEqualTo("Paragraphs 2. and 3.");
    assertThat(fold(siblings("recital", "(1)", "(2)", "(3)"))).isEqualTo("Recitals (1) to (3)");
    assertThat(fold(siblings("indent", "—", "—"))).isEqualTo("2 indents");
    assertThat(fold(siblings("subparagraph", ""))).isEqualTo("1 subparagraph");
    assertThat(
            fold(
                List.of(
                    new Sibling("anx/pnt_1", "point", "1."),
                    new Sibling("anx/lvl_1", "level", ""),
                    new Sibling("anx/pnt_1.1", "point", "1.1"))))
        .isEqualTo("Points 1. to 1.1 (3 provisions)");

    var first = new Sibling("anx_I", "annex", "ANHANG I");
    var second = new Sibling("anx_II", "annex", "ANHANG II");
    var third = new Sibling("anx_III", "annex", "ANHANG III");

    assertThat(fold(List.of(first, second))).isEqualTo("Annexes I and II");
    assertThat(fold(List.of(first, second, third))).isEqualTo("Annexes I to III");
    assertThat(span(List.of(first, new Sibling("anx_I/pnt_1", "point", "1."), third)))
        .isEqualTo("Annexes I to III (3 provisions)");

    // The eId has no code for an attachment, so the name keeps the word of the legal text.
    var attachmentA = new Sibling("anx/level_ATTACHMENT-1-A", "level", "ATTACHMENT 1-A");
    var attachmentB = new Sibling("anx/level_ATTACHMENT-1-B", "level", "ATTACHMENT 1-B");
    var attachmentC = new Sibling("anx/level_ATTACHMENT-1-C", "level", "ATTACHMENT 1-C");
    assertThat(fold(List.of(attachmentA))).isEqualTo("ATTACHMENT 1-A");
    assertThat(fold(List.of(attachmentA, attachmentB)))
        .isEqualTo("Attachment 1-A and Attachment 1-B");
    assertThat(fold(List.of(attachmentA, attachmentB, attachmentC)))
        .isEqualTo("Attachment 1-A to Attachment 1-C");

    assertThat(
            span(
                List.of(
                    new Sibling("anx/pnt_11.1.3", "point", "11.1.3"),
                    new Sibling("anx/pnt_11.2.7", "point", "11.2.7"),
                    new Sibling("anx/pnt_11.2.7/pnt_a", "point", "(a)"),
                    new Sibling("anx/pnt_11.2.7/pnt_b", "point", "(b)"))))
        .isEqualTo("Points 11.1.3 to 11.2.7(b) (4 provisions)");
    assertThat(span(siblings("indent", "—", "—"))).isEqualTo("2 provisions");

    var attachment = new Sibling("anx/level_ATTACHMENT-1-A", "level", "ATTACHMENT 1-A");
    var point = new Sibling("anx/pnt_6.1.2", "level", "6.1.2");
    var nameless = new Sibling("anx/level_ATTACHMENT-1-A/level_1", "level", "");

    assertThat(fold(List.of(attachment, point))).isEqualTo("Attachment 1-A to point 6.1.2");
    assertThat(fold(List.of(point, attachment))).isEqualTo("Point 6.1.2 to attachment 1-A");
    assertThat(span(List.of(attachment, nameless, point)))
        .isEqualTo("Attachment 1-A to point 6.1.2 (3 provisions)");
  }

  @Test
  void saysNothingOfAPreambleOnlyOneTextHas() {
    var compared = comparison("02015R1998-20260101", "02015R1998-20260322");
    var without =
        new Comparison(
            compared.from(), compared.to(), compared.differences(), compared.closing(), Side.LATER);

    assertThat(ComponentFixtures.view(without).passages())
        .containsExactlyElementsOf(ComponentFixtures.view(compared).passages());
  }

  @Test
  void givesEachOfTwoDifferencesAtOneEIdTheAddressOfItsOwnFragment() {
    // From 15 November 2015 to 1 January 2026, the later text keeps point 6.1.3, which 2019/103
    // deleted, and has the point 6.1.3 that 2022/1174 inserted.
    var compared =
        Comparing.differences(DIFFER, sample("32015R1998"), sample("02015R1998-20260101"));
    var page =
        CompareAddress.ofFragment(
            "/eli/reg_impl/2015/1998/eng/compare/differences",
            LocalDate.of(2015, 11, 15),
            LocalDate.of(2026, 1, 1),
            null,
            null);

    assertThat(compared.differences())
        .filteredOn(difference -> difference.eId().equals("anx/pnt_6.1.3"))
        .extracting(difference ->
            difference.kind() + " " + ComponentFixtures.alone(difference).fragment(page))
        .containsExactly(
            "DELETED /eli/reg_impl/2015/1998/eng/compare/difference?from=2015-11-15&to=2026-01-01"
                + "&eId=anx%2Fpnt_6.1.3&deleted=true",
            "INSERTED /eli/reg_impl/2015/1998/eng/compare/difference?from=2015-11-15&to=2026-01-01"
                + "&eId=anx%2Fpnt_6.1.3");
  }

  private static String text(Message message) {
    return Words.in(Locale.UK).text(message);
  }

  private static Element text(String celex) {
    return LegalTexts.stored(LegalTexts.sample("06.02.1/" + celex + ".xml"));
  }

  private static String fold(List<Sibling> siblings) {
    return text(DifferencesView.fold(siblings));
  }

  private static String span(List<Sibling> siblings) {
    return text(DifferencesView.span(siblings));
  }

  private static String passage(Passage passage) {
    return switch (passage) {
      case Lead lead -> "lead";
      case Fold fold -> text(fold.label());
      case Shown shown -> String.valueOf(shown.number());
    };
  }

  private static List<Sibling> siblings(String kind, String... nums) {
    return Arrays.stream(nums).map(num -> new Sibling(kind + "_" + num, kind, num)).toList();
  }

  private static Comparison comparison(String from, String to) {
    var compared = Comparing.differences(DIFFER, text(from), text(to));
    return new Comparison(
        new TextId(1),
        new TextId(1),
        compared.differences(),
        compared.closing(),
        compared.withoutPreamble());
  }

  /** The sample text {@code celex}, in whichever folder of the converter's samples it is. */
  private static Element sample(String celex) {
    var path =
        LegalTexts.samples()
            .filter(each -> each.endsWith("/" + celex + ".xml"))
            .findFirst()
            .orElseThrow();
    return LegalTexts.stored(LegalTexts.sample(path));
  }

  @Test
  void namesAnOccurrenceWithNoNumByTheNearestNumberedOccurrenceThatItIsIn() {
    assertThat(text(DifferencesView.within("anx/level_ATTACHMENT-3-B/level_1/level_1")))
        .isEqualTo("In Attachment 3-B");
    assertThat(text(DifferencesView.within("art_5/unp_1"))).isEqualTo("In Article 5");
    assertThat(text(DifferencesView.within("anx/level_2"))).isEqualTo("In the annex");
    assertThat(text(DifferencesView.within("pbl"))).isEqualTo("A provision with no number");
  }

  /** The comparison that the views of the page show, on the outline of the October text. */
  static final RecordedComparison RECORDED = RecordedComparison.marchToOctober();

  private static final String PAGE = RecordedComparison.AVSEC + "?from=2026-03-22&to=2026-10-01";

  @Test
  void writesTheControlsAndEachDifferenceWithItsEditsAndItsSidenote() {
    var differences = RECORDED.differencesView();

    assertThat(differences.select(".controls b").text()).isEqualTo("6 provisions are different");
    assertThat(differences.select(".controls .by").text()).isEqualTo("by 2026/449");
    assertThat(differences.select(".controls .legend").text())
        .contains("inserted")
        .doesNotContain("corrigendum");
    assertThat(differences.select("nav.views .view").eachText())
        .containsExactly("Differences", "Whole text", "Synopsis");
    assertThat(differences.select("nav.views a.view").eachAttr("href"))
        .containsExactly(PAGE, PAGE + "&view=whole", PAGE + "&view=synopsis");
    assertThat(differences.select("nav.views [aria-current]").eachText())
        .containsExactly("Differences");
    assertThat(differences.select("section.difference").eachAttr("id"))
        .containsExactly(
            "difference-1",
            "difference-2",
            "difference-3",
            "difference-4",
            "difference-5",
            "difference-6");
    var c = Objects.requireNonNull(differences.getElementById("anx/pnt_8.1.2.3/pnt_c"));
    assertThat(Objects.requireNonNull(c.parent()).classNames()).contains("list");
    assertThat(c.select("ins.diff").text())
        .isEqualTo(
            "applied in accordance with Attachment 6-J to the Annex to Implementing Decision"
                + " C(2015) 8005");
    var sidenote = differences.expectFirst("#difference-1 .sidenote");
    assertThat(sidenote.select(".made").text()).isEqualTo("Replaced by 2026/449");
    assertThat(sidenote.select("> span.applies").eachText())
        .containsExactly(
            "2026/449 · OJ L, 2026/449, 2.3.2026 · applies from 1 October 2026 · Article 2 of"
                + " 2026/449 ↗ (opens EUR-Lex)");
    assertThat(sidenote.select(".applies a").attr("href"))
        .startsWith("https://eur-lex.europa.eu/")
        .endsWith("#art_2");
    assertThat(sidenote.select(".before, details, shared-dates")).isEmpty();
  }

  @Test
  void foldsTheOccurrencesThatAreTheSameAndLeadsEachOccurrenceThatHoldsADifference() {
    var book = RECORDED.differencesView().expectFirst("div.differences > div.book");

    assertThat(book.select("> details.fold > summary").eachText())
        .containsExactly(
            "Articles 1 to 3 — no differences · show",
            "Points 1. to 8.1.2.2 (429 provisions) — no differences · show",
            "Points (a) and (b) — no differences · show",
            "Point (d) — no differences · show",
            "Point (f) — no differences · show",
            "Points 8.1.2.4 to 9.1.2.2 — no differences · show",
            "Points (a) and (b) — no differences · show",
            "Point (d) — no differences · show",
            "Point (f) — no differences · show",
            "Point 9.1.2.4 to attachment 12-P — no differences · show");
    assertThat(book.select("> details.fold").get(2).attr("hx-get"))
        .isEqualTo(
            "/content/2/occurrences?first=anx%2Fpnt_8.1.2.3%2Fpnt_a&last=anx%2Fpnt_8.1.2.3%2Fpnt_b");
    assertThat(book.select("> div.lead")).hasSize(3);
    assertThat(book.select("nav.pager")).isEmpty();
  }

  @Test
  void writesADeletedDifferenceAndNamesNoActInTheControlsWhereSeveralActsMadeTheDifferences() {
    var differences =
        RecordedComparison.of(
                RecordedComparison.AVSEC,
                "32015R1998",
                LocalDate.of(2016, 2, 29),
                LocalDate.of(2017, 6, 7))
            .differencesView();

    var deleted = differences.expectFirst("div.book > section.difference#difference-134");
    assertThat(deleted.attr("data-kind")).isEqualTo("deleted");
    assertThat(deleted.getElementById("anx/pnt_12.7.1.4")).isNotNull();
    assertThat(differences.select(".controls .by")).isEmpty();
  }

  @Test
  void writesAnAnnexThatAnActInsertedWholeAsABoxThatLoadsItsOutlineOrItsText() {
    var vis =
        RecordedComparison.of(
            "/eli/reg/2008/767/eng/compare",
            "32008R0767",
            LocalDate.of(2017, 12, 29),
            LocalDate.of(2025, 10, 12));
    var annex =
        vis.shown().stream()
            .filter(shown -> shown.difference().eId().equals("anx_II"))
            .findFirst()
            .orElseThrow();
    var page = vis.address(ComparisonView.DIFFERENCES);

    var section = vis.differencesView().expectFirst("#difference-" + annex.number());
    assertThat(section.select("> div.annex-fold")).hasSize(1);
    assertThat(section.select("[id^='anx_II/']")).isEmpty();
    assertThat(
            section.select("div.annex-fold button[hx-target='next .fold-text']").eachAttr("hx-get"))
        .containsExactly(page.outline("anx_II"), annex.fragment(page));
  }

  @Test
  void aComparisonOfATextWithItselfHasNoLineThatFollowsTheReaderAndNoPieces() {
    var same =
        RecordedComparison.of(
                RecordedComparison.AVSEC,
                "32015R1998",
                LocalDate.of(2026, 3, 22),
                LocalDate.of(2026, 3, 22))
            .differencesView();

    var outline = same.expectFirst("div.outlined > act-outline > nav.outline.counted");
    assertThat(outline.attr("aria-label"))
        .isEqualTo(RecordedComparison.WORDS.text("outline.label"));
    assertThat(outline.select("> div.outline-top > p.outline-head")).hasSize(1);
    assertThat(outline.select("div.outline-top button.outline-rail[aria-pressed=false]"))
        .hasSize(1);
    assertThat(outline.select("p.outline-follow")).isEmpty();
    assertThat(outline.select("> div.rail-map > span.rail-total").text()).isEqualTo("0");
    var view = same.expectFirst("div.outlined > div.differences");
    assertThat(view.attr("data-view")).isEqualTo("differences");
    var children = view.children();
    assertThat(children.stream().map(each -> each.tagName() + "." + each.className()))
        .containsExactly(
            "template.", "div.controls", "div.book legal-text legal-text-consolidated");
    assertThat(children.getFirst().id()).isEqualTo("sidenote-pieces");
    assertThat(children.getFirst().childNodes()).isEmpty();
    assertThat(view.select("> div.controls b").text()).isEqualTo("No provisions are different");
  }

  @Test
  void aDifferenceIsCorrectedOnlyWhenCorrigendaAloneMadeIt() {
    assertThat(written(sidenote(List.of(CORRIGENDUM))).hasClass("corrected")).isTrue();
    assertThat(written(sidenote(List.of(CORRIGENDUM, A2026_449))).hasClass("corrected")).isFalse();
    assertThat(written(null).hasClass("corrected")).isFalse();
  }

  private static final ActIdentifier CORRIGENDUM = new ActIdentifier("32015R1998R(01)");
  private static final ActIdentifier A2026_449 = new ActIdentifier("32026R0449");

  /**
   * Returns a constructed changed difference with {@code sidenote}, as the Differences view writes
   * it.
   */
  private static org.jsoup.nodes.Element written(@Nullable SidenoteView sidenote) {
    var changed = ComponentFixtures.difference(Kind.CHANGED, "Changed words");
    var shown = new Shown(3, changed, ComponentFixtures.label(changed));
    var page = RECORDED.address(ComparisonView.DIFFERENCES);
    var view =
        new ComparedView(
            new DifferencesView(
                Message.of("differences.count").with("count", 1), List.of(shown), List.of(3)),
            new OutlineView(List.of()),
            sidenote == null ? Map.of() : Map.of(3, sidenote),
            SidenotePieces.of(List.of()),
            page,
            ControlsView.views(page, ComparisonView.DIFFERENCES),
            new ControlsView.Legend(false, false, false, null));
    return Jsoup.parse(
            ComparisonViews.differences(
                RecordedComparison.WORDS, view, "", new ImageBindings(null, null)))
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
}
