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
 * {@snippet
 *  lang="properties" file="comparison/who-made-a-change.feature" region="tags-of-a-cell-and-a-row"}
 *
 * @param cell the tags in the cell. Empty for a row.
 * @param cells for a row: the tags in each of its cells, in order. Empty for a cell.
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
    if (!cell.isEmpty()) {
      return cell;
    }
    if (!row.isEmpty()) {
      return row;
    }
    var common = common();
    if (!common.isEmpty()) {
      return common;
    }
    if (!table.isEmpty()) {
      return table;
    }
    return occurrence;
  }

  /** Returns the tags of the tagged cells of the row if all of them have the same tags. */
  private List<Tag> common() {
    var tagged = cells.stream().filter(tags -> !tags.isEmpty()).distinct().toList();
    return tagged.size() == 1 ? tagged.getFirst() : List.of();
  }
}
