// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.occurrence;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.paragraph;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.pointWithNum;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.text;
import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Replaced;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Occurrences.Occurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests {@link Pairing}: which occurrence of the later text is which occurrence of the earlier
 * text. The tests cover the shapes that no example of the rules (how-two-texts-pair.feature)
 * covers.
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

  /**
   * A row of the table gives the earlier points, the later points, the pairs (later=earlier), the
   * later points without a pair and the earlier points without a pair.
   */
  @ParameterizedTest(name = "{0}")
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          in a language with letters that are not ASCII | a (α) A replaced Έλεγχος ασφαλείας επιβατών με ανιχνευτή μετάλλων | a (α) B inserted Νέο στοιχείο για τους ελέγχους; b (β) B renumbered Έλεγχος ασφαλείας επιβατών με ανιχνευτή μετάλλων και εκρηκτικών | b=a | a |
          a deleted point before it has some of its words | a (a) A replaced The competent authority shall maintain records of all inspections.; b (b) A replaced The competent authority shall conduct security screening and inspections.; c (c) A replaced The competent authority shall verify compliance with safety standards. | a (a) A replaced The competent authority shall maintain records of all inspections.; b (b) B renumbered The competent authority shall verify compliance with safety standards and rules. | b=c | | b
          less than half of the words are in the two | a (a) A replaced The competent authority shall maintain records of all inspections.; b (b) A replaced Security rules for maritime ports and terminal facilities. | a (a) A replaced The competent authority shall maintain records of all inspections.; b (b) B renumbered Civil aviation operations conducted by licensed commercial air carriers. | | b | b
          """)
  void pairsARenumberedPointByAlikeWords(
      String name,
      String earlier,
      String later,
      @Nullable String pairs,
      @Nullable String laterWithoutAPair,
      @Nullable String earlierWithoutAPair) {
    assertPairs(points(earlier), points(later), pairs, laterWithoutAPair, earlierWithoutAPair);
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          another act renumbers a point that an earlier act renumbered | 12 12. ActW replaced Old point twelve wording.; 13 13. ActX renumbered Point thirteen wording. | 13 13. ActY renumbered Old point twelve wording. | 13=12 | | 13
          the same act renumbers again, with another tag id | 12 12. ActX/M001 replaced Old point twelve wording.; 13 13. ActX/M001 renumbered Point thirteen wording. | 13 13. ActX/M002 renumbered Old point twelve wording. | 13=12 | | 13
          both texts have the same tags | 12 12. ActW replaced Point twelve wording.; 13 13. ActX renumbered Point thirteen wording. | 12 12. ActW replaced Point twelve wording.; 13 13. ActX renumbered Point thirteen wording. | 12=12 13=13 | |
          both texts have the same tag, and the words change | 13 13. ActX renumbered Point thirteen old text. | 13 13. ActX renumbered Point thirteen new text. | 13=13 | |
          """)
  void pairsAPointWithATagLeftFromAnEarlierRenumbering(
      String name,
      String earlier,
      String later,
      @Nullable String pairs,
      @Nullable String laterWithoutAPair,
      @Nullable String earlierWithoutAPair) {
    assertPairs(points(earlier), points(later), pairs, laterWithoutAPair, earlierWithoutAPair);
  }

  private static void assertPairs(
      Element earlier,
      Element later,
      @Nullable String pairs,
      @Nullable String laterWithoutAPair,
      @Nullable String earlierWithoutAPair) {
    for (var pair : ends(pairs)) {
      var eIds = pair.split("=", -1);
      assertThat(was(earlier, later, eId(eIds[0]))).as(pair).hasValue(eId(eIds[1]));
    }
    for (var point : ends(laterWithoutAPair)) {
      assertThat(was(earlier, later, eId(point))).as(point).isEmpty();
    }
    for (var point : ends(earlierWithoutAPair)) {
      assertThat(is(earlier, later, eId(point))).as(point).isEmpty();
    }
  }

  /**
   * The text of the points that {@code row} gives, separated by ";". Each point is the end of its
   * eId, its num, the act of its tag (with "/" and the tag id, if it has one), its modification and
   * its words.
   */
  private static Element points(String row) {
    return text(
        Arrays.stream(row.split(";", -1))
            .map(point -> point.strip().split(" ", 5))
            .map(point -> {
              var tag = point[2].split("/", -1);
              return pointWithNum(
                  eId(point[0]),
                  point[1],
                  point[4],
                  tag[0],
                  tag.length > 1 ? tag[1] : "",
                  point[3]);
            })
            .toArray(Element[]::new));
  }

  private static List<String> ends(@Nullable String cell) {
    return cell == null ? List.of() : List.of(cell.split(" ", -1));
  }

  private static String eId(String end) {
    return "1/pnt_" + end;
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
   * One replacement in Cellar is at point 3.4 of Annex I and at point 3.5 of Annex II. The two
   * points show the same number, but the last parts of their eIds are different, so they do not
   * pair.
   */
  @Test
  void doesNotPairAReplacedOccurrenceWithAnotherLastPartOfItsEid() {
    var earlier =
        text(
            paragraph(
                "anx_I",
                "ANNEX I",
                "",
                paragraph(
                    "anx_I/pnt_3.4", "3.4", "Screening of hold baggage shall use equipment.")),
            paragraph("anx_II", "ANNEX II", ""));
    var later =
        text(
            paragraph("anx_I", "ANNEX I", ""),
            paragraph(
                "anx_II",
                "ANNEX II",
                "",
                paragraph("anx_II/pnt_3.5", "3.4", "Cargo shall be protected from interference.")));
    var replaced = Set.of(new Replaced(Set.of("anx_I/pnt_3.4", "anx_II/pnt_3.5")));

    assertThat(was(earlier, later, "anx_II/pnt_3.5", Set.of())).isEmpty();
    assertThat(was(earlier, later, "anx_II/pnt_3.5", replaced)).isEmpty();
  }

  /**
   * One replacement in Cellar is at point 3.4 of Annex I and at point 3.4 of Annex II. The two
   * points show different numbers, but the last parts of their eIds are the same, so they pair.
   */
  @Test
  void pairsAReplacedOccurrenceWithTheSameLastPartOfItsEidAndAnotherNumber() {
    var earlier =
        text(
            paragraph(
                "anx_I",
                "ANNEX I",
                "",
                paragraph(
                    "anx_I/pnt_3.4", "3.4", "Screening of hold baggage shall use equipment.")),
            paragraph("anx_II", "ANNEX II", ""));
    var later =
        text(
            paragraph("anx_I", "ANNEX I", ""),
            paragraph(
                "anx_II",
                "ANNEX II",
                "",
                paragraph("anx_II/pnt_3.4", "3.5", "Cargo shall be protected from interference.")));
    var replaced = Set.of(new Replaced(Set.of("anx_I/pnt_3.4", "anx_II/pnt_3.4")));

    assertThat(was(earlier, later, "anx_II/pnt_3.4", Set.of())).isEmpty();
    assertThat(was(earlier, later, "anx_II/pnt_3.4", replaced)).hasValue("anx_I/pnt_3.4");
  }

  /**
   * Each of the sections has a point (a), which moves into an unnumbered occurrence of its section
   * and changes its wording. So many occurrences that pair with none share the number (a). Each
   * pairs with the one of its own section, as that one is the only one there. The last section has
   * two such points in the later text, so neither pairs.
   */
  @Test
  void pairsEachOfManyPointsWithOneNumberWithinItsOwnSection() {
    var sections = 20;
    var earlier = new Element[sections];
    var later = new Element[sections];
    for (var i = 0; i < sections; i++) {
      var section = "sec_" + (i + 1);
      var words = "Screening of passengers at airport " + (i + 1) + " shall be carried out ";
      earlier[i] =
          paragraph(
              section,
              String.valueOf(i + 1),
              "Section " + (i + 1),
              paragraph(section + "/pnt_a", "(a)", words + "by hand."));
      var moved = paragraph(section + "/wrp/pnt_a", "(a)", words + "by hand search.");
      later[i] =
          paragraph(
              section,
              String.valueOf(i + 1),
              "Section " + (i + 1),
              i < sections - 1
                  ? occurrence(section + "/wrp", moved)
                  : occurrence(
                      section + "/wrp",
                      moved,
                      paragraph(section + "/wrp/pnt_a_2", "(a)", words + "by hand again.")));
    }
    var before = text(earlier);
    var after = text(later);

    for (var i = 1; i < sections; i++) {
      assertThat(was(before, after, "sec_" + i + "/wrp/pnt_a")).hasValue("sec_" + i + "/pnt_a");
    }
    assertThat(was(before, after, "sec_20/wrp/pnt_a")).isEmpty();
    assertThat(was(before, after, "sec_20/wrp/pnt_a_2")).isEmpty();
  }

  /**
   * The eId of the occurrence of {@code earlier} that the occurrence {@code eId} of {@code later}
   * pairs with.
   */
  private static Optional<String> was(Element earlier, Element later, String eId) {
    return was(earlier, later, eId, Set.of());
  }

  /**
   * The eId of the occurrence of {@code earlier} that the occurrence {@code eId} of {@code later}
   * pairs with, when Cellar records {@code replaced}.
   */
  private static Optional<String> was(
      Element earlier, Element later, String eId, Set<Replaced> replaced) {
    var before = Comparing.occurrences(earlier);
    var after = Comparing.occurrences(later);
    return Optional.ofNullable(
            PAIRS.pairing(before, after, replaced).was(Objects.requireNonNull(after.get(eId), eId)))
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
            PAIRS.pairing(before, after, Set.of()).is(Objects.requireNonNull(before.get(eId), eId)))
        .map(Occurrence::eId);
  }
}
