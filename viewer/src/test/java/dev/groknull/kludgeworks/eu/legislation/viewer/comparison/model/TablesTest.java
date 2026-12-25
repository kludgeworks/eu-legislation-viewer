// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.block;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.descendants;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.occurrence;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.row;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.table;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.text;
import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.CellChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class TablesTest {
  private static final Differ DIFFER = ComparisonServices.get(Differ.class);
  private static final Wording WORDING = ComparisonServices.get(Wording.class);

  @Test
  void stampsLaterTextCoordinatesAndResolvesMultiRowColspanHeaders() {
    var headerBand =
        List.of(
            headerRow(headerCell("Commodity", 1, 2), headerCell("Maximum limits", 2, 1)),
            headerRow(headerCell("Ethephon", 1, 1), headerCell("Metalaxyl", 1, 1)));
    var beforeTable =
        new Element(
            "table",
            Map.of(),
            List.of(
                headerBand.getFirst(),
                headerBand.get(1),
                row("Apples", "0,5", "1,0"),
                row("Pears", "0,5", "1,0")),
            "");
    var afterTable =
        new Element(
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
    var difference = Comparing.differences(DIFFER, from, to).differences().getFirst();

    assertThat(difference.proseEdited()).isFalse();
    assertThat(difference.tables()).hasSize(1);
    var table = difference.tables().getFirst();
    assertThat(table.rows()).hasSize(2);

    var insertedRow = table.rows().getFirst();
    assertThat(insertedRow.kind()).isEqualTo(Kind.INSERTED);
    assertThat(insertedRow.index().later()).isEqualTo(2);
    assertThat(table.rowId(insertedRow)).isEqualTo("t0-r2");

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

    // Stamped attributes stay intact even after RowFolds cuts unchanged rows.
    var kept = difference.kept();
    var stampedCells =
        descendants(kept.shown()).stream()
            .filter(el ->
                ("td".equals(el.name()) || "th".equals(el.name())) && el.attribute("cell") != null)
            .map(el -> el.attribute("cell"))
            .toList();
    assertThat(stampedCells).contains("t0-r4-c1");
    assertThat(stampedCells).contains("t0-r2-c0", "t0-r2-c1", "t0-r2-c2");
  }

  @Test
  void distinguishesBlankValueChangesFromContentChanges() {
    var beforeTable =
        table(headerRow(headerCell("Code", 1, 1), headerCell("Ethephon", 1, 1)), row("010", ""));
    var afterTable =
        table(headerRow(headerCell("Code", 1, 1), headerCell("Ethephon", 1, 1)), row("010", "0,5"));

    var diff =
        Comparing.differences(
                DIFFER,
                legalText(occurrence("anx_I", beforeTable)),
                legalText(occurrence("anx_I", afterTable)))
            .differences()
            .getFirst();

    var changedCell = diff.tables().getFirst().rows().getFirst().cells().getFirst();
    assertThat(changedCell.change()).isEqualTo(CellChange.VALUE);
    assertThat(changedCell.column()).isEqualTo("Ethephon");
  }

  @Test
  void detectsProseAndTableCoEditsInSameOccurrence() {
    var from = legalText(occurrence("anx_I", block("p", "Old note."), table(row("A", "1"))));
    var to = legalText(occurrence("anx_I", block("p", "New note."), table(row("A", "2"))));

    var diff = Comparing.differences(DIFFER, from, to).differences().getFirst();
    assertThat(diff.proseEdited()).isTrue();
    assertThat(diff.tables()).hasSize(1);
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
    var before = new Element("tr", Map.of(), List.of(wide("x", 4), wide("y", 4), cell("1")), "");
    var after = new Element("tr", Map.of(), List.of(wide("x", 4), wide("y", 4), cell("2")), "");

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
  void theTagOfATableIsNotATagOfTheOccurrence() {
    var tag =
        new Element(
            "tag", Map.of("amendingAct", "32026R0742", "modification", "replaced"), List.of(), "");
    var before = occurrence("anx_I", table(row("A", "1")), table(row("B", "1")));
    var after = occurrence("anx_I", table(tag, row("A", "2")), table(row("B", "2")));

    var difference =
        Comparing.differences(DIFFER, legalText(before), legalText(after)).differences().getFirst();

    assertThat(difference.tags().later()).isEmpty();
    assertThat(difference.tables())
        .extracting(Difference.Table::tags)
        .containsExactly(
            List.of(new Difference.Tag("32026R0742", Modification.REPLACED, null)), List.of());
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
            .filter(element -> element.name().equals("table"))
            .toList();
    assertThat(inner).hasSize(1);
    assertThat(descendants(inner.getFirst()))
        .filteredOn(element -> element.name().startsWith("diff:"))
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
            .filter(element -> "anx_I/level_1/pnt_3".equals(element.attribute("eId")))
            .findFirst()
            .orElseThrow();
    return point.children().stream()
        .filter(element -> element.name().equals("table"))
        .filter(table -> descendants(table).stream().anyMatch(each -> each.name().equals("table")))
        .findFirst()
        .orElseThrow();
  }

  private static Element wide(String text, int colspan) {
    return new Element(
        "td", Map.of("colspan", Integer.toString(colspan)), List.of(block("p", text)), "");
  }

  private static Element caption(Element... blocks) {
    return new Element("caption", Map.of(), List.of(blocks), "");
  }

  private static Element taggedBlock(String text, String act) {
    return new Element(
        "p",
        Map.of(),
        List.of(
            new Element(
                "tag", Map.of("amendingAct", act, "modification", "replaced"), List.of(), ""),
            new Element("t", Map.of("v", text), List.of(), "")),
        "");
  }

  private static Element legalText(Element... occurrences) {
    return new Element(
        "legalText",
        Map.of(),
        List.of(new Element("body", Map.of(), List.of(occurrences), "")),
        "");
  }

  private static Element headerRow(Element... cells) {
    return new Element("tr", Map.of("header", "true"), List.of(cells), "");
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
    return new Element("td", attrs, List.of(block("p", text)), "");
  }

  private static Element cell(String text) {
    return new Element("td", Map.of(), List.of(block("p", text)), "");
  }

  private static Element taggedCell(String text, String act, String mod) {
    return new Element(
        "td",
        Map.of(),
        List.of(
            new Element(
                "p",
                Map.of(),
                List.of(
                    new Element(
                        "tag", Map.of("amendingAct", act, "modification", mod), List.of(), ""),
                    new Element("t", Map.of("v", text), List.of(), "")),
                "")),
        "");
  }

  private static Element taggedCellRow(String firstText, Element second, Element third) {
    return new Element("tr", Map.of(), List.of(cell(firstText), second, third), "");
  }
}
