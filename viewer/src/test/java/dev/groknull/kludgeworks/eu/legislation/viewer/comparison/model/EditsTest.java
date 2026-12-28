// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.descendants;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.row;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.said;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.table;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.text;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests {@link Edits} on tables, piece by piece. The rule is table-row-by-row
 * (how-two-texts-pair.feature), whose example has rows inserted and deleted whole. These tests
 * cover what it does not: the edits in the cells of a changed row, and a changed row with a row
 * inserted before it.
 */
class EditsTest {
  private static final Edits EDITS = ComparisonServices.get(Edits.class);

  @Test
  void pairsAChangedRowWithTheRowItWasNotWithARowInsertedBeforeIt() {
    var edited =
        EDITS.compared(
            table(
                row("Acacia", "all third countries"),
                row("Alnus", "all third countries"),
                row("Betula", "all third countries")),
            table(
                row("Acacia", "all third countries"),
                row("Albizia", "Israel"),
                row("Alnus", "all third countries other than the United Kingdom"),
                row("Betula", "all third countries")));
    assertThat(edited.element().children())
        .extracting(BuiltTexts::said)
        .containsExactly(
            "Acaciaall third countries",
            "[+Albizia][+Israel]",
            "Alnusall third countries[+ other than the United Kingdom]",
            "Betulaall third countries");
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("changedRows")
  void comparesAChangedRowCellByCell(
      String name, Element earlier, Element later, String row, List<String> cells) {
    var edited = EDITS.compared(earlier, later).element();
    var changed =
        descendants(edited).stream()
            .filter(each -> each.name().equals("tr") && said(each).contains(row))
            .findFirst()
            .orElseThrow();
    assertThat(changed.children())
        .filteredOn(each -> each.name().equals("td"))
        .extracting(BuiltTexts::said)
        .containsExactlyElementsOf(cells);
  }

  private static Stream<Arguments> changedRows() {
    return Stream.of(
        // As 2018/2019 of 23 June 2025: a list inserted in the cell of Alnus.
        arguments(
            "the cell of Alnus in 2018/2019",
            tableOf(text("02018R2019-20250220"), "anx/level_1/pnt_1"),
            tableOf(text("02018R2019-20250623"), "anx/level_1/pnt_1"),
            "Alnus",
            List.of(
                "ex0602",
                "Alnus Mill.[+, other than:][+up to 2-year-old graftwood of ][+Alnus cordata][+,"
                    + " ][+Alnus glutinosa][+ and ][+Alnus incana][+, with a maximum diameter of"
                    + " 12\u00a0mm, originating in the United Kingdom;][+up to 7-year-old plants"
                    + " for planting of ][+Alnus cordata][+, ][+Alnus glutinosa][+ and ][+Alnus"
                    + " incana][+, with a maximum diameter of 40\u00a0mm at the base of the stem,"
                    + " originating in the United Kingdom.]")),
        arguments(
            "a changed cell under a cell that is the same",
            table(row("A", "1"), row("B", "2")),
            table(row("A", "1"), row("B", "20")),
            "B",
            List.of("B", "[-2][+20]")));
  }

  /** The table in the own blocks of the occurrence {@code eId} of {@code text}. */
  private static Element tableOf(Element text, String eId) {
    return Objects.requireNonNull(Comparing.occurrences(text).get(eId), eId).blocks().stream()
        .flatMap(block -> Stream.concat(Stream.of(block), descendants(block).stream()))
        .filter(each -> each.name().equals("table"))
        .findFirst()
        .orElseThrow();
  }
}
