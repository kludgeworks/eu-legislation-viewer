// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.List;

/**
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
    var tagged = cells.stream().filter(tags -> !tags.isEmpty()).toList();
    if (tagged.size() == 1) {
      return tagged.getFirst();
    }
    if (!table.isEmpty()) {
      return table;
    }
    return occurrence;
  }
}
