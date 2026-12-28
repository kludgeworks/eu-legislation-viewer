// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.paragraph;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.pointWithNum;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.text;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Occurrences.Occurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests {@link Pairing}: which occurrence of the later text is which occurrence of the earlier
 * text. The tests cover the shapes that no example of the rules covers
 * (how-two-texts-pair.feature): renumbered occurrences with occurrences in them, words that are
 * only alike, another language, weak evidence, tags left from an earlier renumbering, and moves of
 * a holder by its words.
 */
class PairingTest {
  private static final PairsOfTwoTexts PAIRS = ComparisonServices.get(PairsOfTwoTexts.class);

  @Test
  void leavesSubPointsInsideDeletedPointWhenNextPointIsRenumberedUp() {
    var earlier =
        text(
            pointWithNum("1/pnt_a", "(a)", "Alpha", "A", "replaced"),
            pointWithNum(
                "1/pnt_b",
                "(b)",
                "Bravo",
                "A",
                "replaced",
                pointWithNum("1/pnt_b/sub_1", "(i)", "Item 1", "A", "replaced")),
            pointWithNum("1/pnt_c", "(c)", "Charlie", "A", "replaced"));
    var later =
        text(
            pointWithNum("1/pnt_a", "(a)", "Alpha", "A", "replaced"),
            pointWithNum("1/pnt_b", "(b)", "Charlie", "B", "renumbered"));

    assertThat(was(earlier, later, "1/pnt_b")).hasValue("1/pnt_c");
    assertThat(is(earlier, later, "1/pnt_b")).isEmpty();
    assertThat(is(earlier, later, "1/pnt_b/sub_1")).isEmpty();
  }

  @Test
  void pairsSubPointsOfRenumberedPoint() {
    var earlier =
        text(
            pointWithNum(
                "1/pnt_b",
                "(b)",
                "Bravo",
                "A",
                "replaced",
                pointWithNum("1/pnt_b/sub_1", "(i)", "Item 1", "A", "replaced")));
    var later =
        text(
            pointWithNum("1/pnt_a", "(a)", "Alpha", "B", "inserted"),
            pointWithNum(
                "1/pnt_c",
                "(c)",
                "Bravo",
                "B",
                "renumbered",
                pointWithNum("1/pnt_c/sub_1", "(i)", "Item 1", "B", "replaced")));

    assertThat(was(earlier, later, "1/pnt_a")).isEmpty();
    assertThat(was(earlier, later, "1/pnt_c")).hasValue("1/pnt_b");
    assertThat(was(earlier, later, "1/pnt_c/sub_1")).hasValue("1/pnt_b/sub_1");
  }

  @Test
  void pairsRenumberedPointWhoseWordingAlsoChanged() {
    var earlier =
        text(
            pointWithNum(
                "1/pnt_a",
                "(a)",
                "screening of passengers shall be carried out by walk-through metal detection",
                "A",
                "replaced"));
    var later =
        text(
            pointWithNum(
                "1/pnt_b",
                "(b)",
                "screening of passengers shall be conducted by walk-through metal detection and"
                    + " explosives detection",
                "B",
                "renumbered"));

    assertThat(was(earlier, later, "1/pnt_b")).hasValue("1/pnt_a");
  }

  @Test
  void pairsRenumberedPointsInNonAsciiLanguageByWordingSimilarity() {
    var earlier =
        text(
            pointWithNum(
                "1/pnt_a",
                "(α)",
                "Έλεγχος ασφαλείας επιβατών με ανιχνευτή μετάλλων",
                "A",
                "replaced"));
    var later =
        text(
            pointWithNum("1/pnt_a", "(α)", "Νέο στοιχείο για τους ελέγχους", "B", "inserted"),
            pointWithNum(
                "1/pnt_b",
                "(β)",
                "Έλεγχος ασφαλείας επιβατών με ανιχνευτή μετάλλων και εκρηκτικών",
                "B",
                "renumbered"));

    assertThat(was(earlier, later, "1/pnt_a")).isEmpty();
    assertThat(was(earlier, later, "1/pnt_b")).hasValue("1/pnt_a");
  }

  @Test
  void pairsRenumberedPointCorrectlyWhenDeletedSiblingHasOverlappingWording() {
    var earlier =
        text(
            pointWithNum(
                "1/pnt_a",
                "(a)",
                "The competent authority shall maintain records of all inspections.",
                "A",
                "replaced"),
            pointWithNum(
                "1/pnt_b",
                "(b)",
                "The competent authority shall conduct security screening and inspections.",
                "A",
                "replaced"),
            pointWithNum(
                "1/pnt_c",
                "(c)",
                "The competent authority shall verify compliance with safety standards.",
                "A",
                "replaced"));
    var later =
        text(
            pointWithNum(
                "1/pnt_a",
                "(a)",
                "The competent authority shall maintain records of all inspections.",
                "A",
                "replaced"),
            pointWithNum(
                "1/pnt_b",
                "(b)",
                "The competent authority shall verify compliance with safety standards and rules.",
                "B",
                "renumbered"));

    assertThat(was(earlier, later, "1/pnt_b")).hasValue("1/pnt_c");
    assertThat(is(earlier, later, "1/pnt_b")).isEmpty();
  }

  @Test
  void leavesRenumberedPointUnpairedWhenEvidenceIsWeak() {
    var earlier =
        text(
            pointWithNum(
                "1/pnt_a",
                "(a)",
                "The competent authority shall maintain records of all inspections.",
                "A",
                "replaced"),
            pointWithNum(
                "1/pnt_b",
                "(b)",
                "Security rules for maritime ports and terminal facilities.",
                "A",
                "replaced"));
    var later =
        text(
            pointWithNum(
                "1/pnt_a",
                "(a)",
                "The competent authority shall maintain records of all inspections.",
                "A",
                "replaced"),
            pointWithNum(
                "1/pnt_b",
                "(b)",
                "Civil aviation operations conducted by licensed commercial air carriers.",
                "B",
                "renumbered"));

    assertThat(was(earlier, later, "1/pnt_b")).isEmpty();
    assertThat(is(earlier, later, "1/pnt_b")).isEmpty();
  }

  @Test
  void pairsAMovedPointThatAnotherAnnexAlsoHad() {
    // As 692/2008 in 2017: Annex I also had a point 3.2.12.2.1.11, and lost it.
    var earlier =
        text(
            paragraph(
                "anx_I",
                "ANNEX I",
                "",
                paragraph("anx_I/pnt_3.2.1", "3.2.1", "All EDS shall meet standard 3.")),
            paragraph(
                "anx_II",
                "ANNEX II",
                "",
                paragraph(
                    "anx_II/pnt_3.2",
                    "3.2",
                    "Standards for EDS",
                    paragraph(
                        "anx_II/pnt_3.2/pnt_3.2.1", "3.2.1", "All EDS shall meet standard 3.")),
                paragraph("anx_II/pnt_3.3", "3.3", "Tests")));
    var later =
        text(
            paragraph("anx_I", "ANNEX I", ""),
            paragraph(
                "anx_II",
                "ANNEX II",
                "",
                paragraph("anx_II/pnt_3.2", "3.2", "Standards for EDS"),
                paragraph("anx_II/pnt_3.3", "3.3", "Tests"),
                paragraph("anx_II/pnt_3.2.1", "3.2.1", "All EDS shall meet standard 3.")));

    assertThat(was(earlier, later, "anx_II/pnt_3.2.1")).hasValue("anx_II/pnt_3.2/pnt_3.2.1");
    assertThat(is(earlier, later, "anx_I/pnt_3.2.1")).isEmpty();
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("tagsLeftFromAnEarlierRenumbering")
  void pairsAPointWithATagLeftFromAnEarlierRenumbering(
      String name,
      Element earlier,
      Element later,
      Map<String, String> pairs,
      List<String> earlierWithoutAPair) {
    pairs.forEach((laterEId, earlierEId) ->
        assertThat(was(earlier, later, laterEId)).as(laterEId).hasValue(earlierEId));
    earlierWithoutAPair.forEach(
        earlierEId -> assertThat(is(earlier, later, earlierEId)).as(earlierEId).isEmpty());
  }

  private static Stream<Arguments> tagsLeftFromAnEarlierRenumbering() {
    return Stream.of(
        arguments(
            "another act renumbers a point that an earlier act renumbered",
            points(
                point("12", "Old point twelve wording.", "ActW", "replaced"),
                point("13", "Point thirteen wording.", "ActX", "renumbered")),
            points(point("13", "Old point twelve wording.", "ActY", "renumbered")),
            Map.of("1/pnt_13", "1/pnt_12"),
            List.of("1/pnt_13")),
        arguments(
            "the same act renumbers again, with another tag id",
            points(
                point("12", "Old point twelve wording.", "ActX", "M001", "replaced"),
                point("13", "Point thirteen wording.", "ActX", "M001", "renumbered")),
            points(point("13", "Old point twelve wording.", "ActX", "M002", "renumbered")),
            Map.of("1/pnt_13", "1/pnt_12"),
            List.of("1/pnt_13")),
        arguments(
            "both texts have the same tags",
            points(
                point("12", "Point twelve wording.", "ActW", "replaced"),
                point("13", "Point thirteen wording.", "ActX", "renumbered")),
            points(
                point("12", "Point twelve wording.", "ActW", "replaced"),
                point("13", "Point thirteen wording.", "ActX", "renumbered")),
            Map.of("1/pnt_12", "1/pnt_12", "1/pnt_13", "1/pnt_13"),
            List.of()),
        arguments(
            "both texts have the same tag, and the words change",
            points(point("13", "Point thirteen old text.", "ActX", "renumbered")),
            points(point("13", "Point thirteen new text.", "ActX", "renumbered")),
            Map.of("1/pnt_13", "1/pnt_13"),
            List.of()));
  }

  /** The point 1/pnt_{@code number}, with a tag of {@code act}. */
  private static Element point(String number, String words, String act, String modification) {
    return pointWithNum("1/pnt_" + number, number + ".", words, act, modification);
  }

  /** The point 1/pnt_{@code number}, with the tag {@code tag} of {@code act}. */
  private static Element point(
      String number, String words, String act, String tag, String modification) {
    return pointWithNum("1/pnt_" + number, number + ".", words, act, tag, modification);
  }

  private static Element points(Element... points) {
    return text(points);
  }

  /**
   * Point 3.4 moves by its words from Annex I to Annex II, and its point 3.4.2 moves by its words
   * with it. Another point 3.4 of the earlier text goes, so neither point 3.4 is the only one.
   * Point 3.4.2 pairs once: stage 1 in the moved pair does not pair it again by its eId.
   */
  @Test
  void pairsAChildThatMovedByWordsWithItsHolderOnce() {
    var earlier =
        text(
            paragraph(
                "anx_I",
                "ANNEX I",
                "",
                paragraph(
                    "anx_I/pnt_3.4",
                    "3.4",
                    "Screening of hold baggage shall use approved equipment.",
                    paragraph(
                        "anx_I/pnt_3.4/pnt_1", "3.4.1", "Explosive detection systems shall apply."),
                    paragraph(
                        "anx_I/pnt_3.4/pnt_2", "3.4.2", "Hand searches shall be done by staff."))),
            paragraph(
                "anx_II",
                "ANNEX II",
                "",
                paragraph(
                    "anx_II/pnt_3.4",
                    "3.4",
                    "Cargo shall be protected from unauthorised interference.",
                    paragraph(
                        "anx_II/pnt_3.4/pnt_2", "3.4.2", "Known consignors shall be listed."))));
    var later =
        text(
            paragraph("anx_I", "ANNEX I", ""),
            paragraph(
                "anx_II",
                "ANNEX II",
                "",
                paragraph(
                    "anx_II/pnt_3.5",
                    "3.4",
                    "Screening of hold baggage shall use approved equipment.",
                    paragraph(
                        "anx_II/pnt_3.5/pnt_1",
                        "3.4.2",
                        "Hand searches shall be done by staff."))));

    assertThat(was(earlier, later, "anx_II/pnt_3.5")).hasValue("anx_I/pnt_3.4");
    assertThat(was(earlier, later, "anx_II/pnt_3.5/pnt_1")).hasValue("anx_I/pnt_3.4/pnt_2");
    assertThat(is(earlier, later, "anx_I/pnt_3.4/pnt_1")).isEmpty();
  }

  /**
   * Point 3.4 moves by its words from Annex I to Annex II, and its point (a) moves by its words
   * with it. Point (b) stood after point (a), and is now in it: it moves into point (a). The point
   * 3.4 of Annex II with its own point (a) goes, so neither point 3.4 is the only one.
   */
  @Test
  void pairsAnOccurrenceThatMovedIntoAPairOfOneBatch() {
    var earlier =
        text(
            paragraph(
                "anx_I",
                "ANNEX I",
                "",
                paragraph(
                    "anx_I/pnt_3.4",
                    "3.4",
                    "Screening of hold baggage shall use approved equipment.",
                    paragraph("anx_I/pnt_3.4/pnt_a", "(a)", "Explosive detection systems apply."),
                    paragraph(
                        "anx_I/pnt_3.4/pnt_b", "(b)", "Hand searches shall be done by staff."))),
            paragraph(
                "anx_II",
                "ANNEX II",
                "",
                paragraph(
                    "anx_II/pnt_3.4",
                    "3.4",
                    "Cargo shall be protected from unauthorised interference.",
                    paragraph(
                        "anx_II/pnt_3.4/pnt_a", "(a)", "Known consignors shall be listed."))));
    var later =
        text(
            paragraph("anx_I", "ANNEX I", ""),
            paragraph(
                "anx_II",
                "ANNEX II",
                "",
                paragraph(
                    "anx_II/pnt_3.5",
                    "3.4",
                    "Screening of hold baggage shall use approved equipment.",
                    paragraph(
                        "anx_II/pnt_3.5/pnt_a",
                        "(a)",
                        "Explosive detection systems apply.",
                        paragraph(
                            "anx_II/pnt_3.5/pnt_a/pnt_b",
                            "(b)",
                            "Hand searches shall be done by staff.")))));

    assertThat(was(earlier, later, "anx_II/pnt_3.5")).hasValue("anx_I/pnt_3.4");
    assertThat(was(earlier, later, "anx_II/pnt_3.5/pnt_a")).hasValue("anx_I/pnt_3.4/pnt_a");
    assertThat(was(earlier, later, "anx_II/pnt_3.5/pnt_a/pnt_b")).hasValue("anx_I/pnt_3.4/pnt_b");
  }

  /**
   * The eId of the occurrence of {@code earlier} that the occurrence {@code eId} of {@code later}
   * pairs with.
   */
  private static Optional<String> was(Element earlier, Element later, String eId) {
    var before = Comparing.occurrences(earlier);
    var after = Comparing.occurrences(later);
    return Optional.ofNullable(
            PAIRS.pairing(before, after).was(Objects.requireNonNull(after.get(eId), eId)))
        .map(Occurrence::eId);
  }

  /**
   * The eId of the occurrence of {@code later} that the occurrence {@code eId} of {@code earlier}
   * pairs with.
   */
  private static Optional<String> is(Element earlier, Element later, String eId) {
    var before = Comparing.occurrences(earlier);
    var after = Comparing.occurrences(later);
    return Optional.ofNullable(
            PAIRS.pairing(before, after).is(Objects.requireNonNull(before.get(eId), eId)))
        .map(Occurrence::eId);
  }
}
