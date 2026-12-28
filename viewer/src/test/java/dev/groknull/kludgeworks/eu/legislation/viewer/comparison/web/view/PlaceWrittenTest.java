// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.DifferenceViews;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Shown;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBinding;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBindings;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests the wording at one place of a comparison and the wording of one provision on the two days,
 * on constructed differences of 2015/1998 between its consolidations of 22 March and 1 October
 * 2026.
 */
class PlaceWrittenTest {
  private static final Words WORDS = Words.in(Locale.UK);
  private static final CompareAddress PAGE =
      CompareAddress.ofFragment(
          "/eli/reg_impl/2015/1998/eng/compare/place",
          LocalDate.of(2026, 3, 22),
          LocalDate.of(2026, 10, 1),
          null,
          null);
  private static final List<Shown> ALL =
      List.of(shown(Kind.INSERTED), shown(Kind.DELETED), shown(Kind.CHANGED));

  /** Article 1 of 2015/1998 is the same in its texts of 22 March and of 1 October 2026. */
  @ParameterizedTest
  @CsvSource({"false, place.same", "true, sides.same"})
  void saysThatAPlaceWithNoDifferenceHasTheSameWordingInBothTexts(boolean sides, String key) {
    var avsec = RecordedComparison.marchToOctober();
    var place = sides ? avsec.sides("art_1") : avsec.place("art_1", null);

    assertThat(place.body().children()).hasSize(1);
    assertThat(place.expectFirst("p.hint").text()).isEqualTo(WORDS.text(key));
  }

  /**
   * 2019/413 changed points of Attachment 5-A, which the text of 15 March 2021 tags at chapter 5.
   */
  @Test
  void aLeadSaysWhichActTheTextTagsAtThePlaceOfItsChanges() {
    var avsec =
        RecordedComparison.of(
            RecordedComparison.AVSEC,
            "32015R1998",
            LocalDate.of(2020, 7, 2),
            LocalDate.of(2021, 3, 15));

    assertThat(
            avsec.place("anx/pnt_5", new ActIdentifier("32019R0413")).expectFirst("p.hint").text())
        .isEqualTo(WORDS.text(Message.of("place.tagged").with("act", "2019/413")));
    assertThat(RecordedComparison.marchToOctober().place("anx/pnt_8.1.2.3", null).select("p.hint"))
        .isEmpty();
  }

  @Test
  void aPlaceWithAnInsertionADeletionAndAChangeGivesEachTheClassOfItsKind() {
    assertThat(place(ALL, null).select("div.book > div.place-difference").eachAttr("class"))
        .containsExactly(
            "place-difference difference-inserted",
            "place-difference difference-deleted",
            "place-difference difference-changed");
  }

  static Stream<Arguments> absent() {
    return Stream.of(
        // 2024/1619 inserted paragraph 3 of Article 100 of 2013/36.
        arguments(
            RecordedComparison.of(
                "/eli/dir/2013/36/eng/compare",
                "32013L0036",
                LocalDate.of(2025, 1, 17),
                LocalDate.of(2026, 1, 11)),
            "art_100/par_3",
            "from"),
        // 2017/815 deleted point 12.7.1.4 of the annex of 2015/1998.
        arguments(
            RecordedComparison.of(
                RecordedComparison.AVSEC,
                "32015R1998",
                LocalDate.of(2016, 2, 29),
                LocalDate.of(2017, 6, 7)),
            "anx/pnt_12.7.1.4",
            "to"));
  }

  @ParameterizedTest
  @MethodSource("absent")
  void theTextWithoutTheProvisionSaysThatItIsAbsentInTheSidesAndInTheSynopsis(
      RecordedComparison comparison, String eId, String without) {
    var with = without.equals("from") ? "to" : "from";
    var number =
        comparison.shown().stream()
            .filter(each -> each.difference().eId().equals(eId))
            .findFirst()
            .orElseThrow()
            .number();

    var side = comparison.sides(eId).expectFirst("div.ledger-row");
    var row = comparison.synopsisView().expectFirst("div.ledger-row#difference-" + number);
    for (var each : List.of(side, row)) {
      assertThat(each.select("> div." + without + " > p.absent")).hasSize(1);
      assertThat(each.select("> div." + with + " > p.absent")).isEmpty();
    }
  }

  @Test
  void theHeadOfTheSidesNamesTheTwoDays() {
    var days =
        RecordedComparison.marchToOctober()
            .sides("anx/pnt_8.1.2.3/pnt_c")
            .select("div.ledger-head > div.column > span.day");

    assertThat(days.eachText()).containsExactly("22 March 2026", "1 October 2026");
  }

  @Test
  void aDeletedDifferenceHasTheImagesOfTheEarlierText() {
    var images =
        new ImageBindings(
            new ImageBinding(new TextId(20), Set.of("new.tif"), "v1"),
            new ImageBinding(new TextId(10), Set.of("old.tif"), "v1"));
    var shown =
        List.of(
            ComponentFixtures.alone(ComponentFixtures.pictured(Kind.DELETED, "old.tif")),
            ComponentFixtures.alone(ComponentFixtures.pictured(Kind.CHANGED, "old.tif")));

    var place = Jsoup.parse(DifferenceViews.place(WORDS, shown, PAGE, null, images));
    var sides = Jsoup.parse(DifferenceViews.sides(WORDS, shown, PAGE, images));

    assertThat(place.select("div.difference-deleted img.img").eachAttr("src"))
        .containsExactly("/images/10/old.tif?v=v1");
    assertThat(place.select("div.difference-changed img")).isEmpty();
    assertThat(place.select("div.difference-changed span.img[data-src='old.tif']")).hasSize(1);
    assertThat(
            sides.select("div.ledger-row[data-kind='deleted'] > div.from img.img").eachAttr("src"))
        .containsExactly("/images/10/old.tif?v=v1");
    assertThat(sides.select("div.ledger-row[data-kind='changed'] img")).isEmpty();
  }

  private static Shown shown(Kind kind) {
    return ComponentFixtures.alone(ComponentFixtures.difference(kind, kind.name()));
  }

  private static Document place(List<Shown> shown, @Nullable Message lead) {
    return Jsoup.parse(
        DifferenceViews.place(WORDS, shown, PAGE, lead, new ImageBindings(null, null)));
  }
}
