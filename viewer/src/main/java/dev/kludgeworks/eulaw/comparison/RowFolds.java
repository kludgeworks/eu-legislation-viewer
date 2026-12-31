// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison;

import static dev.kludgeworks.eulaw.content.AttributeNames.COLSPAN;
import static dev.kludgeworks.eulaw.content.AttributeNames.HEADER;
import static dev.kludgeworks.eulaw.content.AttributeNames.ROWSPAN;
import static dev.kludgeworks.eulaw.content.ElementNames.ROW_GROUP;
import static dev.kludgeworks.eulaw.content.ElementNames.TR;

import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.ElementNames;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * Folds the rows of a difference's tables that are the same in both texts. A changed table can have
 * thousands of rows and only a few changes. The views send the rows that changed, a row of context
 * on each side, and a fold for each longer run of other rows. A fold loads its rows when the reader
 * opens it.
 *
 * <p>The tables of an occurrence are numbered from 0, in the order of the text. A table in a cell
 * of another table is not numbered, and its rows are not folded: it is folded or shown with its
 * row. The rows of a table are numbered from 0, in the order of the text, through its row groups. A
 * fold names its rows by these numbers: {@code table="2" first="10" last="40"} stands for rows 10
 * to 40 of the third table. The views give it the address that loads those rows.
 *
 * <ul>
 *   <li>A row with an edit is kept, as is a header row.
 *   <li>Rows that a cell spans are kept or folded together.
 *   <li>A run is folded only within one row group, and only if it has {@link #LEAST} rows or more.
 * </ul>
 *
 * <p>The fold is a {@code diff:rows} element. The act puts the rows back from the later text before
 * it writes the text. A comparison is kept with its rows folded ({@link Difference#kept}), so
 * folding an occurrence again leaves a table that has folds as it is.
 */
public final class RowFolds {

  /** The name of a fold of rows. */
  public static final String FOLD = "diff:rows";

  /** The attribute of a fold with the number of its table in the occurrence. */
  public static final String TABLE = "table";

  /** The attribute of a fold with the number of its first row in its table. */
  public static final String FIRST = "first";

  /** The attribute of a fold with the number of its last row in its table. */
  public static final String LAST = "last";

  /** The rows kept on each side of a row with an edit. */
  static final int CONTEXT = 1;

  /** The fewest rows that are folded. Fewer rows show as they are. */
  static final int LEAST = 3;

  private static final Set<String> EDITS = Set.of("diff:ins", "diff:del");

  private RowFolds() {}

  /**
   * Returns {@code occurrence} with the runs of rows in its tables folded. A table that has folds
   * already stays as it is.
   */
  public static Element of(Element occurrence) {
    return new Folding().occurrence(occurrence);
  }

  /**
   * Returns the rows {@code first} to {@code last} of table {@code table} of {@code occurrence}, as
   * they are. Returns none if it has no such table or rows.
   */
  public static List<Element> rows(Element occurrence, int table, int first, int last) {
    var found = table < 0 ? null : table(occurrence, table);
    if (found == null) {
      return List.of();
    }
    var all = new ArrayList<Element>();
    rows(found, all);
    if (first < 0 || first > last || last >= all.size()) {
      return List.of();
    }
    return List.copyOf(all.subList(first, last + 1));
  }

  /** Adds the rows of {@code element}, through its row groups, to {@code rows}. */
  private static void rows(Element element, List<Element> rows) {
    for (var child : element.children()) {
      if (TR.equals(child.name())) {
        rows.add(child);
      } else if (ROW_GROUP.equals(child.name())) {
        rows(child, rows);
      }
    }
  }

  /** Returns the table numbered {@code number}, or null if there is none. */
  private static @Nullable Element table(Element occurrence, int number) {
    var tables = new ArrayList<Element>();
    tables(occurrence, tables);
    return number < tables.size() ? tables.get(number) : null;
  }

  /** Adds the tables in {@code element} to {@code tables}, in order, but not those in a row. */
  private static void tables(Element element, List<Element> tables) {
    if (TR.equals(element.name())) {
      return;
    }
    if (ElementNames.TABLE.equals(element.name())) {
      tables.add(element);
    }
    element.children().forEach(child -> tables(child, tables));
  }

  private static boolean edited(Element element) {
    return EDITS.contains(element.name()) || element.children().stream().anyMatch(RowFolds::edited);
  }

  /** Folds the tables of one occurrence, numbering them in the order of the text. */
  private static final class Folding {
    private int tables;

    /** The number of the next row of the table being folded. */
    private int row;

    Element occurrence(Element element) {
      if (ElementNames.TABLE.equals(element.name())) {
        var number = tables++;
        if (hasFolds(element)) {
          return element;
        }
        var outer = row;
        row = 0;
        var folded = rowsOf(element, number);
        row = outer;
        return folded;
      }
      if (element.children().isEmpty()) {
        return element;
      }
      return copy(element, element.children().stream().map(this::occurrence).toList());
    }

    /**
     * Returns {@code element}, a table or a row group of table {@code table}, with its runs folded.
     */
    private Element rowsOf(Element element, int table) {
      var children = new ArrayList<Element>();
      var rows = new ArrayList<Element>();
      for (var child : element.children()) {
        if (TR.equals(child.name())) {
          rows.add(child);
          continue;
        }
        children.addAll(folded(rows, table));
        rows.clear();
        if (ROW_GROUP.equals(child.name())) {
          children.add(rowsOf(child, table));
        } else {
          children.add(occurrence(child));
        }
      }
      children.addAll(folded(rows, table));
      return copy(element, children);
    }

    /**
     * Returns {@code rows}, the rows side by side in one table or row group, with their runs
     * folded. The first is numbered {@link #row}, which moves past them.
     */
    private List<Element> folded(List<Element> rows, int table) {
      if (rows.isEmpty()) {
        return List.of();
      }
      // The rows that a cell spans stay together, as one block.
      var blocks = new ArrayList<Block>();
      for (var start = 0; start < rows.size(); ) {
        var end = start;
        for (var i = start; i <= end && i < rows.size(); i++) {
          end = Math.max(end, i + span(rows.get(i)) - 1);
        }
        end = Math.min(end, rows.size() - 1);
        blocks.add(new Block(start, end));
        start = end + 1;
      }
      var kept = new boolean[blocks.size()];
      for (var b = 0; b < blocks.size(); b++) {
        for (var i = blocks.get(b).start(); i <= blocks.get(b).end(); i++) {
          var each = rows.get(i);
          if ("true".equals(each.attribute(HEADER)) || edited(each)) {
            for (var near = Math.max(0, b - CONTEXT);
                near <= Math.min(blocks.size() - 1, b + CONTEXT);
                near++) {
              kept[near] = true;
            }
            break;
          }
        }
      }
      var first = row;
      row += rows.size();
      var out = new ArrayList<Element>();
      var b = 0;
      while (b < blocks.size()) {
        if (kept[b]) {
          out.addAll(rows.subList(blocks.get(b).start(), blocks.get(b).end() + 1));
          b++;
          continue;
        }
        var end = b;
        while (end + 1 < blocks.size() && !kept[end + 1]) {
          end++;
        }
        var from = blocks.get(b).start();
        var to = blocks.get(end).end();
        if (to - from + 1 < LEAST) {
          out.addAll(rows.subList(from, to + 1));
        } else {
          out.add(fold(width(rows), table, first + from, first + to));
        }
        b = end + 1;
      }
      return out;
    }

    /** Returns the fold of rows {@code from} to {@code to} of table {@code table}. */
    private static Element fold(int columns, int table, int from, int to) {
      var attributes =
          Map.of(
              "rows",
              String.valueOf(to - from + 1),
              "columns",
              String.valueOf(columns),
              TABLE,
              String.valueOf(table),
              FIRST,
              String.valueOf(from),
              LAST,
              String.valueOf(to));
      return new Element(FOLD, attributes, List.of(), "");
    }
  }

  /** Returns whether {@code table} has folds, in it or in its row groups. */
  private static boolean hasFolds(Element table) {
    return table.children().stream()
        .anyMatch(child ->
            FOLD.equals(child.name()) || (ROW_GROUP.equals(child.name()) && hasFolds(child)));
  }

  /**
   * Rows that a cell spans, kept or folded together: {@code start} to {@code end}, of their run.
   */
  @ValueObject
  private record Block(int start, int end) {}

  /** Returns how many columns the widest of {@code rows} spans, each cell its colspan. */
  private static int width(List<Element> rows) {
    var widest = 1;
    for (var row : rows) {
      var width = 0;
      for (var cell : row.children()) {
        width += number(cell.attribute(COLSPAN));
      }
      widest = Math.max(widest, width);
    }
    return widest;
  }

  /** Returns how many rows {@code row} spans: the most rows that one of its cells spans. */
  private static int span(Element row) {
    var most = 1;
    for (var cell : row.children()) {
      most = Math.max(most, number(cell.attribute(ROWSPAN)));
    }
    return most;
  }

  /** Returns a colspan or a rowspan. One if there is none. */
  private static int number(@Nullable String span) {
    return span == null ? 1 : Integer.parseInt(span);
  }

  private static Element copy(Element element, List<Element> children) {
    return new Element(element.name(), element.attributes(), children, element.text());
  }
}
