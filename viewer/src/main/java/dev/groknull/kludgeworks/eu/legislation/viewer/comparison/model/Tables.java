// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.CellChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Table;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.TableCell;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.TableRow;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Edits.Edited;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Compares tables row by row and cell by cell, stamps shared-text cell coordinates ({@code
 * t{table}-r{row}-c{col}} and {@code del-t{table}-r{row}-c{col}}) onto edited elements, and records
 * compact per-row and per-cell diffs with resolved column headers and local markers.
 */
final class Tables {

  record Diffed(Edited edited, Table table) {}

  private Tables() {}

  /** Compares {@code was} and {@code is}, stamping cell coordinates for both texts. */
  static Diffed diff(int tableIndex, int earlierTableIndex, Element was, Element is) {
    var earlierHeaders = HeaderGrid.resolve(was);
    var laterHeaders = HeaderGrid.resolve(is);
    var walker = new DiffWalker(tableIndex, earlierTableIndex, earlierHeaders, laterHeaders);
    var edited = walker.diffContainer(was, is);
    var table =
        new Table(tableIndex, earlierTableIndex, -1, tableTags(is), List.copyOf(walker.rows));
    return new Diffed(edited, table);
  }

  /** Marks an inserted whole table in {@code is}, recording all non-header rows as inserted. */
  static Diffed inserted(int tableIndex, Element is) {
    var headers = HeaderGrid.resolve(is);
    var rows = new ArrayList<TableRow>();
    var stamped = stampWholeTable(is, tableIndex, false, -1, headers, rows);
    var edited = WhatCountsAsADifference.whatTheEditsShow(null, stamped);
    return new Diffed(edited, new Table(tableIndex, -1, -1, tableTags(is), rows));
  }

  /** Marks a deleted whole table in {@code was}, recording all non-header rows as deleted. */
  static Diffed deleted(int earlierTableIndex, int standingBefore, Element was) {
    var headers = HeaderGrid.resolve(was);
    var rows = new ArrayList<TableRow>();
    var stamped = stampWholeTable(was, earlierTableIndex, true, standingBefore, headers, rows);
    var edited = WhatCountsAsADifference.whatTheEditsShow(stamped, null);
    return new Diffed(
        edited, new Table(-1, earlierTableIndex, standingBefore, tableTags(was), rows));
  }

  private static Element stampWholeTable(
      Element table,
      int tableIndex,
      boolean deleted,
      int standingBefore,
      HeaderGrid headers,
      List<TableRow> rows) {
    var rowCounter = new int[] {0};
    return mapRows(
        table,
        row -> stampWholeRow(row, tableIndex, deleted, standingBefore, headers, rowCounter, rows));
  }

  private static Element stampWholeRow(
      Element row,
      int tableIndex,
      boolean deleted,
      int standingBefore,
      HeaderGrid headers,
      int[] rowCounter,
      List<TableRow> rows) {
    int r = rowCounter[0]++;
    String rowId = (deleted ? "del-t" : "t") + tableIndex + "-r" + r;
    var cells = new ArrayList<TableCell>();
    var newChildren = new ArrayList<Element>(row.children().size());
    int c = 0;
    for (var child : row.children()) {
      if (isCell(child)) {
        int cellIdx = c++;
        String cellId = rowId + "-c" + cellIdx;
        newChildren.add(withAttr(child, "cell", cellId));
        var col = headers.column(r, cellIdx);
        var tags = ownTags(child);
        if (deleted) {
          cells.add(
              new TableCell(
                  -1, cellIdx, -1, Kind.DELETED, CellChange.WHOLE_ROW, col, tags, List.of()));
        } else {
          cells.add(
              new TableCell(
                  cellIdx, -1, -1, Kind.INSERTED, CellChange.WHOLE_ROW, col, tags, List.of()));
        }
      } else {
        newChildren.add(child);
      }
    }
    var rowTags = directTags(row);
    if (deleted) {
      rows.add(new TableRow(-1, r, Kind.DELETED, standingBefore, rowTags, List.of(), cells));
    } else {
      rows.add(new TableRow(r, -1, Kind.INSERTED, -1, rowTags, List.of(), cells));
    }
    return withAttr(Differ.copy(row, newChildren), "cell", rowId);
  }

  private static Element mapRows(
      Element container, java.util.function.Function<Element, Element> transformRow) {
    var out = new ArrayList<Element>(container.children().size());
    for (var child : container.children()) {
      if ("tr".equals(child.name())) {
        out.add(transformRow.apply(child));
      } else if ("rowGroup".equals(child.name())) {
        out.add(mapRows(child, transformRow));
      } else {
        out.add(child);
      }
    }
    return Differ.copy(container, out);
  }

  private static final class DiffWalker {
    private final int tableIndex;
    private final int earlierTableIndex;
    private final HeaderGrid earlierHeaders;
    private final HeaderGrid laterHeaders;
    private final List<TableRow> rows = new ArrayList<>();
    private int earlierRow;
    private int laterRow;

    DiffWalker(
        int tableIndex, int earlierTableIndex, HeaderGrid earlierHeaders, HeaderGrid laterHeaders) {
      this.tableIndex = tableIndex;
      this.earlierTableIndex = earlierTableIndex;
      this.earlierHeaders = earlierHeaders;
      this.laterHeaders = laterHeaders;
    }

    Edited diffContainer(Element from, Element to) {
      var before = from.children();
      var after = to.children();
      var differing = Pieces.differing(before, after, keys(before), keys(after));
      var byAt = groupByAt(differing);
      var shown = new Pieces.Shown();
      int b = 0;
      for (int a = 0; a <= after.size(); a++) {
        for (var d : byAt.deletes.getOrDefault(a, List.of())) {
          var was = before.get(b++);
          if ("tr".equals(was.name())) {
            shown.delete(a, deletedRow(was));
          } else if ("rowGroup".equals(was.name())) {
            shown.delete(a, deletedRowGroup(was));
          } else if (!WhatCountsAsADifference.keptDeletionIsNotWords(was)) {
            shown.delete(a, WhatCountsAsADifference.whatTheEditsShow(was, null));
          }
        }
        if (a == after.size()) {
          break;
        }
        var is = after.get(a);
        var ch = byAt.changes.get(a);
        var ins = byAt.inserts.get(a);
        if (ins != null) {
          if ("tr".equals(is.name())) {
            shown.replace(a, insertedRow(is));
          } else if ("rowGroup".equals(is.name())) {
            shown.replace(a, insertedRowGroup(is));
          } else {
            shown.replace(a, WhatCountsAsADifference.whatTheEditsShow(null, is));
          }
        } else if (ch != null) {
          var was = before.get(b++);
          if ("tr".equals(was.name()) && "tr".equals(is.name())) {
            shown.replace(a, changedRow(was, is));
          } else if ("rowGroup".equals(was.name()) && "rowGroup".equals(is.name())) {
            shown.replace(a, diffContainer(was, is));
          } else {
            // Mismatched container types (e.g. rowGroup vs tr)
            if ("tr".equals(was.name())) {
              shown.delete(a, deletedRow(was));
            } else if ("rowGroup".equals(was.name())) {
              shown.delete(a, deletedRowGroup(was));
            } else {
              shown.delete(a, WhatCountsAsADifference.whatTheEditsShow(was, null));
            }
            if ("tr".equals(is.name())) {
              shown.replace(a, insertedRow(is));
            } else if ("rowGroup".equals(is.name())) {
              shown.replace(a, insertedRowGroup(is));
            } else {
              shown.replace(a, WhatCountsAsADifference.whatTheEditsShow(null, is));
            }
          }
        } else {
          var was = before.get(b++);
          int countBefore = countRows(was);
          earlierRow += countBefore;
          laterRow += countRows(is);
        }
      }
      return new Edited(Differ.copy(to, shown.of(after)), shown.inserted(), shown.deleted());
    }

    private Edited insertedRow(Element isRow) {
      int r = laterRow++;
      String rowId = "t" + tableIndex + "-r" + r;
      var cells = new ArrayList<TableCell>();
      var children = new ArrayList<Element>(isRow.children().size());
      int c = 0;
      for (var child : isRow.children()) {
        if (isCell(child)) {
          int cellIdx = c++;
          children.add(withAttr(child, "cell", rowId + "-c" + cellIdx));
          cells.add(
              new TableCell(
                  cellIdx,
                  -1,
                  -1,
                  Kind.INSERTED,
                  CellChange.WHOLE_ROW,
                  laterHeaders.column(r, cellIdx),
                  ownTags(child),
                  List.of()));
        } else {
          children.add(child);
        }
      }
      rows.add(new TableRow(r, -1, Kind.INSERTED, -1, directTags(isRow), List.of(), cells));
      return WhatCountsAsADifference.whatTheEditsShow(
          null, withAttr(Differ.copy(isRow, children), "cell", rowId));
    }

    private Edited deletedRow(Element wasRow) {
      int r = earlierRow++;
      String rowId = "del-t" + earlierTableIndex + "-r" + r;
      var cells = new ArrayList<TableCell>();
      var children = new ArrayList<Element>(wasRow.children().size());
      int c = 0;
      for (var child : wasRow.children()) {
        if (isCell(child)) {
          int cellIdx = c++;
          children.add(withAttr(child, "cell", rowId + "-c" + cellIdx));
          cells.add(
              new TableCell(
                  -1,
                  cellIdx,
                  -1,
                  Kind.DELETED,
                  CellChange.WHOLE_ROW,
                  earlierHeaders.column(r, cellIdx),
                  ownTags(child),
                  List.of()));
        } else {
          children.add(child);
        }
      }
      rows.add(new TableRow(-1, r, Kind.DELETED, laterRow, directTags(wasRow), List.of(), cells));
      return WhatCountsAsADifference.whatTheEditsShow(
          withAttr(Differ.copy(wasRow, children), "cell", rowId), null);
    }

    private Edited insertedRowGroup(Element isGroup) {
      var children = new ArrayList<Element>(isGroup.children().size());
      int insWords = 0;
      for (var child : isGroup.children()) {
        if ("tr".equals(child.name())) {
          var e = insertedRow(child);
          children.add(e.element());
          insWords += e.inserted();
        } else {
          var e = WhatCountsAsADifference.whatTheEditsShow(null, child);
          children.add(e.element());
          insWords += e.inserted();
        }
      }
      return new Edited(Differ.copy(isGroup, children), insWords, 0);
    }

    private Edited deletedRowGroup(Element wasGroup) {
      var children = new ArrayList<Element>(wasGroup.children().size());
      int delWords = 0;
      for (var child : wasGroup.children()) {
        if ("tr".equals(child.name())) {
          var e = deletedRow(child);
          children.add(e.element());
          delWords += e.deleted();
        } else if (!WhatCountsAsADifference.keptDeletionIsNotWords(child)) {
          var e = WhatCountsAsADifference.whatTheEditsShow(child, null);
          children.add(e.element());
          delWords += e.deleted();
        }
      }
      return new Edited(Differ.copy(wasGroup, children), 0, delWords);
    }

    private Edited changedRow(Element wasRow, Element isRow) {
      int rEarlier = earlierRow++;
      int rLater = laterRow++;
      var before = wasRow.children();
      var after = isRow.children();
      if (countCells(before, 0, before.size()) == countCells(after, 0, after.size())) {
        return changedCellsInPlace(wasRow, isRow, rEarlier, rLater);
      }
      var differing = Pieces.differing(before, after, keys(before), keys(after));
      var byAt = groupByAt(differing);
      var shown = new Pieces.Shown();
      var rowCells = new ArrayList<TableCell>();

      int[] beforeCellIdx = cellIndexMap(before);
      int[] afterCellIdx = cellIndexMap(after);

      int b = 0;
      for (int a = 0; a <= after.size(); a++) {
        for (var _ : byAt.deletes.getOrDefault(a, List.of())) {
          int bi = b++;
          var was = before.get(bi);
          if (isCell(was)) {
            int ec = beforeCellIdx[bi];
            String cellId = "del-t" + earlierTableIndex + "-r" + rEarlier + "-c" + ec;
            var edited =
                WhatCountsAsADifference.whatTheEditsShow(withAttr(was, "cell", cellId), null);
            shown.delete(a, edited);
            int standingCell =
                (a < afterCellIdx.length && afterCellIdx[a] >= 0)
                    ? afterCellIdx[a]
                    : countCells(after, 0, a);
            rowCells.add(
                new TableCell(
                    -1,
                    ec,
                    standingCell,
                    Kind.DELETED,
                    CellChange.CELL,
                    earlierHeaders.column(rEarlier, ec),
                    ownTags(was),
                    List.of()));
          } else if (!WhatCountsAsADifference.keptDeletionIsNotWords(was)) {
            shown.delete(a, WhatCountsAsADifference.whatTheEditsShow(was, null));
          }
        }
        if (a == after.size()) {
          break;
        }
        var is = after.get(a);
        var ch = byAt.changes.get(a);
        var ins = byAt.inserts.get(a);
        if (ins != null) {
          if (isCell(is)) {
            int lc = afterCellIdx[a];
            String cellId = "t" + tableIndex + "-r" + rLater + "-c" + lc;
            var edited =
                WhatCountsAsADifference.whatTheEditsShow(null, withAttr(is, "cell", cellId));
            shown.replace(a, edited);
            rowCells.add(
                new TableCell(
                    lc,
                    -1,
                    -1,
                    Kind.INSERTED,
                    CellChange.CELL,
                    laterHeaders.column(rLater, lc),
                    ownTags(is),
                    List.of()));
          } else {
            shown.replace(a, WhatCountsAsADifference.whatTheEditsShow(null, is));
          }
        } else if (ch != null) {
          int bi = b++;
          var was = before.get(bi);
          if (isCell(was) && isCell(is)) {
            changedCell(was, is, beforeCellIdx[bi], afterCellIdx[a], rLater, a, shown, rowCells);
          } else {
            shown.delete(a, WhatCountsAsADifference.whatTheEditsShow(was, null));
            shown.replace(a, WhatCountsAsADifference.whatTheEditsShow(null, is));
          }
        } else {
          b++;
        }
      }
      return changedRowOf(wasRow, isRow, rEarlier, rLater, shown, rowCells);
    }

    /**
     * Compares the cells of two rows that have the same number of cells, cell by cell in their
     * order. A cell keeps its column, also when its words change completely: a column that an act
     * gives new words keeps its earlier changes ({@link
     * dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange#tableCellSteps}).
     */
    private Edited changedCellsInPlace(Element wasRow, Element isRow, int rEarlier, int rLater) {
      var before = wasRow.children();
      var after = isRow.children();
      var wasCells = before.stream().filter(Tables::isCell).toList();
      var shown = new Pieces.Shown();
      var rowCells = new ArrayList<TableCell>();
      int c = 0;
      for (int a = 0; a < after.size(); a++) {
        var is = after.get(a);
        if (!isCell(is)) {
          continue;
        }
        int lc = c++;
        var was = wasCells.get(lc);
        if (!Wording.key(was).equals(Wording.key(is))) {
          changedCell(was, is, lc, lc, rLater, a, shown, rowCells);
        }
      }
      return changedRowOf(wasRow, isRow, rEarlier, rLater, shown, rowCells);
    }

    private void changedCell(
        Element was,
        Element is,
        int ec,
        int lc,
        int rLater,
        int at,
        Pieces.Shown shown,
        List<TableCell> rowCells) {
      String cellId = "t" + tableIndex + "-r" + rLater + "-c" + lc;
      var rawEdited = WhatCountsAsADifference.whatTheEditsShow(was, is);
      shown.replace(
          at,
          new Edited(
              withAttr(rawEdited.element(), "cell", cellId),
              rawEdited.inserted(),
              rawEdited.deleted()));
      boolean wasBlank = Wording.key(was).isBlank();
      boolean isBlank = Wording.key(is).isBlank();
      rowCells.add(
          new TableCell(
              lc,
              ec,
              -1,
              Kind.CHANGED,
              wasBlank != isBlank ? CellChange.VALUE : CellChange.CELL,
              laterHeaders.column(rLater, lc),
              ownTags(is),
              ownTags(was)));
    }

    private Edited changedRowOf(
        Element wasRow,
        Element isRow,
        int rEarlier,
        int rLater,
        Pieces.Shown shown,
        List<TableCell> rowCells) {
      if (!rowCells.isEmpty() || !directTags(isRow).equals(directTags(wasRow))) {
        rows.add(
            new TableRow(
                rLater,
                rEarlier,
                Kind.CHANGED,
                -1,
                directTags(isRow),
                directTags(wasRow),
                rowCells));
      }
      return new Edited(
          Differ.copy(isRow, shown.of(isRow.children())), shown.inserted(), shown.deleted());
    }
  }

  private static int countCells(List<Element> children, int from, int to) {
    int c = 0;
    for (int i = from; i < Math.min(to, children.size()); i++) {
      if (isCell(children.get(i))) c++;
    }
    return c;
  }

  private static int[] cellIndexMap(List<Element> children) {
    int[] map = new int[children.size()];
    int c = 0;
    for (int i = 0; i < children.size(); i++) {
      map[i] = isCell(children.get(i)) ? c++ : -1;
    }
    return map;
  }

  private static int countRows(Element element) {
    if ("tr".equals(element.name())) {
      return 1;
    }
    if ("rowGroup".equals(element.name())) {
      int sum = 0;
      for (var c : element.children()) {
        sum += countRows(c);
      }
      return sum;
    }
    return 0;
  }

  record GroupedEvents(
      Map<Integer, Pieces.Changed> changes,
      Map<Integer, Pieces.Inserted> inserts,
      Map<Integer, List<Pieces.Deleted>> deletes) {}

  static GroupedEvents groupByAt(List<Pieces.Differing> differing) {
    var changes = new HashMap<Integer, Pieces.Changed>();
    var inserts = new HashMap<Integer, Pieces.Inserted>();
    var deletes = new HashMap<Integer, List<Pieces.Deleted>>();
    for (var each : differing) {
      switch (each) {
        case Pieces.Changed c -> changes.put(c.at(), c);
        case Pieces.Inserted i -> inserts.put(i.at(), i);
        case Pieces.Deleted d -> deletes.computeIfAbsent(d.at(), _ -> new ArrayList<>()).add(d);
      }
    }
    return new GroupedEvents(changes, inserts, deletes);
  }

  /**
   * Returns what each of {@code elements} is matched on: its name and its {@link Wording#key}. A
   * caption and a row with the same words are not the same part of a table.
   */
  private static List<String> keys(List<Element> elements) {
    return elements.stream().map(element -> element.name() + ":" + Wording.key(element)).toList();
  }

  private static boolean isCell(Element el) {
    var n = el.name();
    return "td".equals(n) || "th".equals(n);
  }

  private static Element withAttr(Element element, String key, String value) {
    var attrs = new LinkedHashMap<>(element.attributes());
    attrs.put(key, value);
    return new Element(element.name(), attrs, element.children(), element.text());
  }

  /** Tags directly on a {@code tr} element (excluding descendants of its cells). */
  static List<Tag> directTags(Element row) {
    var tags = new ArrayList<Tag>();
    for (var child : row.children()) {
      if ("tag".equals(child.name())) {
        addTagElement(child, tags);
      } else if ("changed".equals(child.name()) || "deleted".equals(child.name())) {
        collectTags(child, tags);
      }
    }
    return List.copyOf(tags);
  }

  /**
   * The tags of a table element itself: those on the table and on its row groups, not those in its
   * rows or its cells.
   */
  static List<Tag> tableTags(Element table) {
    var tags = new ArrayList<Tag>();
    for (var child : table.children()) {
      var n = child.name();
      if ("tag".equals(n)) {
        addTagElement(child, tags);
      } else if ("rowGroup".equals(n)) {
        tags.addAll(tableTags(child));
      }
    }
    return List.copyOf(tags);
  }

  /** Local tags anywhere inside a cell, excluding nested occurrences. */
  static List<Tag> ownTags(Element element) {
    var tags = new ArrayList<Tag>();
    collectTags(element, tags);
    return List.copyOf(tags);
  }

  private static void collectTags(Element element, List<Tag> tags) {
    if ("occurrence".equals(element.name())) {
      return;
    }
    var n = element.name();
    if ("tag".equals(n) || "changed".equals(n) || "deleted".equals(n)) {
      addTagElement(element, tags);
    }
    for (var child : element.children()) {
      collectTags(child, tags);
    }
  }

  private static void addTagElement(Element el, List<Tag> tags) {
    var act = el.attribute("amendingAct");
    var mod = el.attribute("modification");
    if (act != null && mod != null) {
      tags.add(new Tag(act, Modification.of(mod), null));
    } else if ("deleted".equals(el.name()) && act != null) {
      tags.add(new Tag(act, Modification.DELETED, null));
    }
  }

  /**
   * Resolves each body cell {@code (row, cellIdx)} of a table to its active {@code
   * tr[header="true"]} column header text, handling {@code colspan} and {@code rowspan}.
   */
  private static final class HeaderGrid {
    private final Map<Long, String> cellHeaders;

    private HeaderGrid(Map<Long, String> cellHeaders) {
      this.cellHeaders = cellHeaders;
    }

    @Nullable String column(int row, int cellIndex) {
      return cellHeaders.get(key(row, cellIndex));
    }

    static HeaderGrid resolve(Element table) {
      var trs = new ArrayList<Element>();
      collectRows(table, trs);
      // A span is at most the size of the table: a table has no more columns than cells. The
      // schema puts no upper limit on a span.
      int columns =
          trs.stream().mapToInt(tr -> countCells(tr.children(), 0, tr.children().size())).sum();
      int rows = trs.size();
      var result = new HashMap<Long, String>();
      var activeHeaders = new HashMap<Integer, String>();
      var spans = new HashMap<Integer, Integer>();
      boolean inHeaderBand = false;

      for (int r = 0; r < trs.size(); r++) {
        var tr = trs.get(r);
        boolean isHeaderRow = "true".equals(tr.attribute("header"));
        if (isHeaderRow && !inHeaderBand) {
          activeHeaders.clear();
        }
        inHeaderBand = isHeaderRow;

        var rowSpansAtStart = Map.copyOf(spans);
        spans.replaceAll((_, remaining) -> remaining - 1);
        spans.values().removeIf(v -> v <= 0);

        int vc = 0;
        int cellIdx = 0;
        for (var child : tr.children()) {
          if (!isCell(child)) {
            continue;
          }
          while (rowSpansAtStart.getOrDefault(vc, 0) > 0) {
            vc++;
          }
          int colspan = Math.min(span(child.attribute("colspan")), columns);
          int rowspan = Math.min(span(child.attribute("rowspan")), rows);
          if (isHeaderRow) {
            var text = cleanHeader(child);
            for (int k = 0; k < colspan; k++) {
              if (text != null) {
                activeHeaders.put(vc + k, text);
              }
            }
            String own = activeHeaders.get(vc);
            if (own != null) {
              result.put(key(r, cellIdx), own);
            }
          } else {
            var col = activeHeaders.get(vc);
            if (col != null) {
              result.put(key(r, cellIdx), col);
            }
          }
          if (rowspan > 1) {
            for (int k = 0; k < colspan; k++) {
              spans.put(vc + k, Math.max(spans.getOrDefault(vc + k, 0), rowspan - 1));
            }
          }
          vc += colspan;
          cellIdx++;
        }
      }
      return new HeaderGrid(result);
    }

    private static void collectRows(Element el, List<Element> trs) {
      for (var c : el.children()) {
        if ("tr".equals(c.name())) {
          trs.add(c);
        } else if ("rowGroup".equals(c.name())) {
          collectRows(c, trs);
        }
      }
    }

    private static int span(@Nullable String value) {
      if (value == null || value.isBlank()) {
        return 1;
      }
      try {
        return Math.max(1, Integer.parseInt(value.strip()));
      } catch (NumberFormatException e) {
        return 1;
      }
    }

    private static @Nullable String cleanHeader(Element cell) {
      var text = Wording.of(cell).replaceAll("\\s+", " ").strip();
      return text.isEmpty() ? null : text;
    }

    private static long key(int row, int cell) {
      return (((long) row) << 32) | (cell & 0xffffffffL);
    }
  }
}
