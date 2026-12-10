// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison.Side;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Fold;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Lead;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Passage;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Shown;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Decoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Encoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.junit.jupiter.api.Test;

/**
 * Tests how the Differences view of {@link DifferencesView} shows the comparison of the
 * consolidations of 2015/1998 of 22 March and 1 October 2026. The differences are the points (c),
 * (e) and (g) of 8.1.2.3 and of 9.1.2.3, changed by 2026/449. The labels of the folds use the nums
 * as the converter writes them.
 */
class DifferencesViewTest {
  static final DifferencesView MARCH_TO_OCTOBER =
      DifferencesView.of(comparison("02015R1998-20260322", "02015R1998-20261001"));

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
  }

  @Test
  void takesTheWordOfANameFromTheBundleAndNotFromTheLegalText() {
    var first = new Sibling("anx_I", "annex", "ANHANG I");
    var second = new Sibling("anx_II", "annex", "ANHANG II");
    var third = new Sibling("anx_III", "annex", "ANHANG III");

    assertThat(fold(List.of(first, second))).isEqualTo("Annexes I and II");
    assertThat(fold(List.of(first, second, third))).isEqualTo("Annexes I to III");
    assertThat(span(List.of(first, new Sibling("anx_I/pnt_1", "point", "1."), third)))
        .isEqualTo("Annexes I to III (3 provisions)");
  }

  @Test
  void keepsTheWordOfTheLegalTextWhereTheEIdHasNoCodeForIt() {
    var first = new Sibling("anx/level_ATTACHMENT-1-A", "level", "ATTACHMENT 1-A");
    var second = new Sibling("anx/level_ATTACHMENT-1-B", "level", "ATTACHMENT 1-B");
    var third = new Sibling("anx/level_ATTACHMENT-1-C", "level", "ATTACHMENT 1-C");

    assertThat(fold(List.of(first))).isEqualTo("ATTACHMENT 1-A");
    assertThat(fold(List.of(first, second))).isEqualTo("Attachment 1-A and Attachment 1-B");
    assertThat(fold(List.of(first, second, third))).isEqualTo("Attachment 1-A to Attachment 1-C");
  }

  @Test
  void namesAFoldAcrossOccurrencesByItsFirstAndLastNumsCitingAPointsWithItsPoint() {
    assertThat(
            span(
                List.of(
                    new Sibling("anx/pnt_11.1.3", "point", "11.1.3"),
                    new Sibling("anx/pnt_11.2.7", "point", "11.2.7"),
                    new Sibling("anx/pnt_11.2.7/pnt_a", "point", "(a)"),
                    new Sibling("anx/pnt_11.2.7/pnt_b", "point", "(b)"))))
        .isEqualTo("Points 11.1.3 to 11.2.7(b) (4 provisions)");
    assertThat(span(siblings("indent", "—", "—"))).isEqualTo("2 provisions");
  }

  @Test
  void namesEachEndOfAFoldOfDifferentSortsByItsOwn() {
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

    assertThat(DifferencesView.of(without).passages())
        .isEqualTo(DifferencesView.of(compared).passages());
  }

  @Test
  void givesEachOfTwoDifferencesAtOneEIdTheAddressOfItsOwnFragment() {
    // From 15 November 2015 to 1 January 2026, the later text keeps point 6.1.3, which 2019/103
    // deleted, and has the point 6.1.3 that 2022/1174 inserted.
    var compared = Differ.differences(sample("32015R1998"), sample("02015R1998-20260101"));
    var page =
        CompareAddress.ofFragment(
            "/eli/reg_impl/2015/1998/eng/compare/differences",
            LocalDate.of(2015, 11, 15),
            LocalDate.of(2026, 1, 1),
            null,
            null);

    assertThat(compared.differences())
        .filteredOn(difference -> difference.eId().equals("anx/pnt_6.1.3"))
        .extracting(difference -> difference.kind() + " " + Shown.alone(difference).fragment(page))
        .containsExactly(
            "DELETED /eli/reg_impl/2015/1998/eng/compare/difference?from=2015-11-15&to=2026-01-01"
                + "&eId=anx%2Fpnt_6.1.3&deleted=true",
            "INSERTED /eli/reg_impl/2015/1998/eng/compare/difference?from=2015-11-15&to=2026-01-01"
                + "&eId=anx%2Fpnt_6.1.3");
  }

  private static String text(Message message) {
    return Words.in(Locale.UK).text(message);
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
    var compared = Differ.differences(text(from), text(to));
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
    return Decoder.element(Encoder.encode(LegalTexts.sample(path)));
  }

  private static Element text(String celex) {
    return Decoder.element(Encoder.encode(LegalTexts.sample("06.02.1/" + celex + ".xml")));
  }

  @Test
  void headsTheChangesThatOneOfTwoOrMoreActsMade() {
    assertThat(text(DifferencesView.either(List.of("2019/413"))))
        .isEqualTo("By this act or by 2019/413");
    assertThat(text(DifferencesView.either(List.of("2019/413", "2021/255"))))
        .isEqualTo("By this act, by 2019/413 or by 2021/255");
  }

  @Test
  void namesAnOccurrenceWithNoNumByTheNearestNumberedOccurrenceThatItIsIn() {
    assertThat(text(DifferencesView.within("anx/level_ATTACHMENT-3-B/level_1/level_1")))
        .isEqualTo("In Attachment 3-B");
    assertThat(text(DifferencesView.within("art_5/unp_1"))).isEqualTo("In Article 5");
    assertThat(text(DifferencesView.within("anx/level_2"))).isEqualTo("In the annex");
    assertThat(text(DifferencesView.within("pbl"))).isEqualTo("A provision with no number");
  }
}
