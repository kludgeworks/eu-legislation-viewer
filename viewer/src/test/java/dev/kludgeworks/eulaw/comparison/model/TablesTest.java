// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.comparison.model.BuiltTexts.block;
import static dev.kludgeworks.eulaw.comparison.model.BuiltTexts.descendants;
import static dev.kludgeworks.eulaw.comparison.model.BuiltTexts.occurrence;
import static dev.kludgeworks.eulaw.comparison.model.BuiltTexts.row;
import static dev.kludgeworks.eulaw.comparison.model.BuiltTexts.table;
import static dev.kludgeworks.eulaw.comparison.model.BuiltTexts.text;
import static org.assertj.core.api.Assertions.assertThat;

import dev.kludgeworks.eulaw.comparison.ComparisonServices;
import dev.kludgeworks.eulaw.comparison.Difference;
import dev.kludgeworks.eulaw.comparison.Difference.CellChange;
import dev.kludgeworks.eulaw.comparison.Difference.Kind;
import dev.kludgeworks.eulaw.content.AttributeName;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.ElementName;
import dev.kludgeworks.eulaw.content.Elements;
import dev.kludgeworks.eulaw.content.Mark;
import dev.kludgeworks.eulaw.content.MarkAttribute;
import dev.kludgeworks.eulaw.content.Modification;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class TablesTest {
  private static final Differ DIFFER = ComparisonServices.get(Differ.class);
  private static final Wording WORDING = ComparisonServices.get(Wording.class);

  @Test
  void stampsLaterTextCoordinatesOnAnInsertedRow() {
    var difference = headerTablesDifference();

    assertThat(difference.proseEdited()).isFalse();
    assertThat(difference.tables()).hasSize(1);
    var table = difference.tables().getFirst();
    assertThat(table.rows()).hasSize(2);

    var insertedRow = table.rows().getFirst();
    assertThat(insertedRow.kind()).isEqualTo(Kind.INSERTED);
    assertThat(insertedRow.index().later()).isEqualTo(2);
    assertThat(table.rowId(insertedRow)).isEqualTo("t0-r2");
  }

  @Test
  void resolvesMultiRowColspanHeadersOfAChangedCell() {
    var table = headerTablesDifference().tables().getFirst();

    var changedRow = table.rows().get(1);
    assertThat(changedRow.kind()).isEqualTo(Kind.CHANGED);
    assertThat(changedRow.index().later()).isEqualTo(4);
    assertThat(changedRow.index().earlier()).isEqualTo(3);
    assertThat(changedRow.cells()).hasSize(1);
    var changedCell = changedRow.cells().getFirst();
    assertThat(table.cellId(changedRow, changedCell)).isEqualTo("t0-r4-c1");
    assertThat(changedCell.column()).isEqualTo("Ethephon");
    assertThat(changedCell.change()).isEqualTo(CellChange.CELL);
    assertThat(changedCell.tags())
        .containsExactly(new Difference.Tag("32026R0742", Modification.REPLACED, null));
  }

  @Test
  void keepsTheStampsAfterTheUnchangedRowsAreCut() {
    var difference = headerTablesDifference();

    // Stamped attributes stay intact even after RowFolds cuts unchanged rows.
    var kept = difference.kept();
    var stampedCells =
        descendants(kept.shown()).stream()
            .filter(el -> el.name() == ElementName.TD && el.attribute(MarkAttribute.CELL) != null)
            .map(el -> el.attribute(MarkAttribute.CELL))
            .toList();
    assertThat(stampedCells).contains("t0-r4-c1");
    assertThat(stampedCells).contains("t0-r2-c0", "t0-r2-c1", "t0-r2-c2");
  }

  /** Returns the difference of two tables whose header has two rows. */
  private static Difference headerTablesDifference() {
    var headerBand =
        List.of(
            headerRow(headerCell("Commodity", 1, 2), headerCell("Maximum limits", 2, 1)),
            headerRow(headerCell("Ethephon", 1, 1), headerCell("Metalaxyl", 1, 1)));
    var beforeTable =
        Elements.element(
            "table",
            Map.of(),
            List.of(
                headerBand.getFirst(),
                headerBand.get(1),
                row("Apples", "0,5", "1,0"),
                row("Pears", "0,5", "1,0")),
            "");
    var afterTable =
        Elements.element(
            "table",
            Map.of(),
            List.of(
                headerBand.getFirst(),
                headerBand.get(1),
                row("Apricots", "0,1", "0,2"),
                row("Apples", "0,5", "1,0"),
                taggedCellRow("Pears", taggedCell("0,8", "32026R0742", "replaced"), cell("1,0"))),
            "");

    var from = legalText(occurrence("anx_I", beforeTable));
    var to = legalText(occurrence("anx_I", afterTable));
    return Comparing.differences(DIFFER, from, to).differences().getFirst();
  }

  @Test
  void anEditOfTheCaptionOfATableIsAnEditOfTheWordsOfTheOccurrence() {
    var before = table(caption(block("p", "Limits")), row("A", "1"));
    var captionOnly = table(caption(taggedBlock("Maximum limits", "32026R0742")), row("A", "1"));
    var withACell =
        table(
            caption(taggedBlock("Maximum limits", "32026R0742")),
            taggedCellRow("A", taggedCell("2", "32026R0449", "replaced"), cell("")));

    for (var after : List.of(captionOnly, withACell)) {
      var difference =
          Comparing.differences(
                  DIFFER,
                  legalText(occurrence("anx_I", before)),
                  legalText(occurrence("anx_I", after)))
              .differences()
              .getFirst();

      assertThat(difference.proseEdited()).isTrue();
      // The tag of the caption is a tag of the occurrence. The tag of the cell is not.
      assertThat(difference.tags().later())
          .containsExactly(new Difference.Tag("32026R0742", Modification.REPLACED, null));
    }
  }

  @Test
  void aCaptionAndARowWithTheSameWordsAreNotTheSamePartOfATable() {
    var before = table(caption(block("p", "Limits")), row("A", "1"));
    var after = table(row("Limits"), row("A", "2"));

    var difference =
        Comparing.differences(
                DIFFER,
                legalText(occurrence("anx_I", before)),
                legalText(occurrence("anx_I", after)))
            .differences()
            .getFirst();

    assertThat(difference.tables().getFirst().rows())
        .extracting(Difference.TableRow::kind)
        .containsExactly(Kind.INSERTED, Kind.CHANGED);
    assertThat(difference.proseEdited()).isTrue();
  }

  @Test
  @Timeout(10)
  void aSpanWiderThanTheTableDoesNotStopTheComparison() {
    var header = headerRow(headerCell("Code", 1, 1), headerCell("Limit", Integer.MAX_VALUE, 1));
    var difference =
        Comparing.differences(
                DIFFER,
                legalText(occurrence("anx_I", table(header, row("010", "1")))),
                legalText(occurrence("anx_I", table(header, row("010", "2")))))
            .differences()
            .getFirst();

    assertThat(difference.tables().getFirst().rows().getFirst().cells().getFirst().column())
        .isEqualTo("Limit");
  }

  @Test
  void aSpanWiderThanTheNumberOfCellsKeepsItsColumns() {
    var header = headerRow(headerCell("A", 8, 1), headerCell("B", 1, 1));
    var before =
        Elements.element("tr", Map.of(), List.of(wide("x", 4), wide("y", 4), cell("1")), "");
    var after =
        Elements.element("tr", Map.of(), List.of(wide("x", 4), wide("y", 4), cell("2")), "");

    var difference =
        Comparing.differences(
                DIFFER,
                legalText(occurrence("anx_I", table(header, before))),
                legalText(occurrence("anx_I", table(header, after))))
            .differences()
            .getFirst();

    assertThat(difference.tables().getFirst().rows().getFirst().cells())
        .extracting(Difference.TableCell::column)
        .containsExactly("B");
  }

  @Test
  void comparesATableInACellOfATableRowByRow() {
    // Point 3 of Annex I to 612/2013, texts of 1 March 2015 and 15 February 2018: a cell of the
    // second table holds a table, and a row of that table changes its words.
    var before = annexTable(text("05.51", "02013R0612-20150301"));
    var after = annexTable(text("05.56", "02013R0612-20180215"));

    var diffed = ComparisonServices.get(Tables.class).diff(1, 1, before, after);

    var row = diffed.table().rows().stream().filter(each -> each.index().later() == 25).findFirst();
    assertThat(row).hasValueSatisfying(r -> assertThat(r.cells()).hasSize(1));
    var cell = row.orElseThrow().cells().getFirst();
    assertThat(cell.column()).isEqualTo("F");
    assertThat(cell.change()).isEqualTo(CellChange.CELL);
    var inner =
        descendants(diffed.edited().element()).stream()
            .filter(element -> element.name() == ElementName.TABLE)
            .toList();
    assertThat(inner).hasSize(1);
    assertThat(descendants(inner.getFirst()))
        .filteredOn(element -> element.name() instanceof Mark)
        .extracting(edit -> edit.name() + " " + WORDING.joined(edit))
        .containsExactly(
            "diff:del point (f) of",
            "diff:del 19(2)",
            "diff:ins 22",
            "diff:del Regulation (EU) No 389",
            "diff:ins Directive 2008/118",
            "diff:del 2012",
            "diff:ins EC",
            "diff:ins X");
  }

  /** Returns the table of point 3 of Annex I to 612/2013 that holds a table in a cell. */
  private static Element annexTable(Element text) {
    var point =
        descendants(text).stream()
            .filter(element -> "anx_I/level_1/pnt_3".equals(element.attribute(AttributeName.E_ID)))
            .findFirst()
            .orElseThrow();
    return point.children().stream()
        .filter(element -> element.name() == ElementName.TABLE)
        .filter(
            table -> descendants(table).stream().anyMatch(each -> each.name() == ElementName.TABLE))
        .findFirst()
        .orElseThrow();
  }

  private static Element wide(String text, int colspan) {
    return Elements.element(
        "td", Map.of("colspan", Integer.toString(colspan)), List.of(block("p", text)), "");
  }

  private static Element caption(Element... blocks) {
    return Elements.element("caption", Map.of(), List.of(blocks), "");
  }

  private static Element taggedBlock(String text, String act) {
    return Elements.element(
        "p",
        Map.of(),
        List.of(
            Elements.element(
                "tag", Map.of("amendingAct", act, "modification", "replaced"), List.of(), ""),
            Elements.element("t", Map.of("v", text), List.of(), "")),
        "");
  }

  private static Element legalText(Element... occurrences) {
    return Elements.element(
        "legalText",
        Map.of(),
        List.of(Elements.element("body", Map.of(), List.of(occurrences), "")),
        "");
  }

  private static Element headerRow(Element... cells) {
    return Elements.element("tr", Map.of("header", "true"), List.of(cells), "");
  }

  private static Element headerCell(String text, int colspan, int rowspan) {
    var attrs = new LinkedHashMap<String, String>();
    attrs.put("header", "true");
    if (colspan > 1) {
      attrs.put("colspan", Integer.toString(colspan));
    }
    if (rowspan > 1) {
      attrs.put("rowspan", Integer.toString(rowspan));
    }
    return Elements.element("td", attrs, List.of(block("p", text)), "");
  }

  private static Element cell(String text) {
    return Elements.element("td", Map.of(), List.of(block("p", text)), "");
  }

  private static Element taggedCell(String text, String act, String mod) {
    return Elements.element(
        "td",
        Map.of(),
        List.of(
            Elements.element(
                "p",
                Map.of(),
                List.of(
                    Elements.element(
                        "tag", Map.of("amendingAct", act, "modification", mod), List.of(), ""),
                    Elements.element("t", Map.of("v", text), List.of(), "")),
                "")),
        "");
  }

  private static Element taggedCellRow(String firstText, Element second, Element third) {
    return Elements.element("tr", Map.of(), List.of(cell(firstText), second, third), "");
  }
}
