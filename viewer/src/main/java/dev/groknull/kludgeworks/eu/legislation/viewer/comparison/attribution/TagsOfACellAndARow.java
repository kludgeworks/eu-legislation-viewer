// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.List;

/**
 * The tags of a cell or a row of a table that the later text has. A cell or a row without tags gets
 * those of the nearest part around it that has some. The answer is the tags of the cell or the row.
 * The first rule that applies gives the answer.
 *
 * @param cell the tags in the cell. Empty for a row.
 * @param row the tags on the row
 * @param cells for a row: the tags in each of its cells, in order. Empty for a cell.
 * @param table the tags on its table
 * @param occurrence the tags of the occurrence that holds the table, outside its tables
 */
record TagsOfACellAndARow(
    List<Tag> cell, List<Tag> row, List<List<Tag>> cells, List<Tag> table, List<Tag> occurrence)
    implements Rule<List<Tag>> {
  TagsOfACellAndARow {
    cell = List.copyOf(cell);
    row = List.copyOf(row);
    cells = List.copyOf(cells);
    table = List.copyOf(table);
    occurrence = List.copyOf(occurrence);
  }

  @Override
  public List<Tag> answer() {
    // The own tags of a cell are the tags in the cell.
    if (!cell.isEmpty()) {
      return cell;
    }
    // The own tags of a row are the tags on the row.
    if (!row.isEmpty()) {
      return row;
    }
    // A row without tags on it takes its cells' tags if all tagged cells have the same tags.
    var common = common();
    if (!common.isEmpty()) {
      return common;
    }
    // Else the tags on its table.
    if (!table.isEmpty()) {
      return table;
    }
    // Else the tags of the occurrence that holds the table: the tags of its words outside its
    // tables.
    return occurrence;
  }

  /** Returns the tags of the tagged cells of the row if all of them have the same tags. */
  private List<Tag> common() {
    var tagged = cells.stream().filter(tags -> !tags.isEmpty()).distinct().toList();
    return tagged.size() == 1 ? tagged.getFirst() : List.of();
  }
}
