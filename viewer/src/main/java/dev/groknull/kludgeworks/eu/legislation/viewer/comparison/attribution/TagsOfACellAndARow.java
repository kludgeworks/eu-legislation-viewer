// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import java.util.List;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.core.annotation.Order;

/**
 * The tags of a cell or a row of a table that the later text has. A cell or a row without tags gets
 * those of the nearest part around it that has some. The answer is the tags of the cell or the row.
 * The first rule that applies gives the answer.
 */
@Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "tags-of-a-cell-and-a-row")
interface TagsOfACellAndARow extends Rule<TagsOfACellAndARow.Facts, List<Tag>> {

  /**
   * The facts that the rules read.
   *
   * @param cell the tags in the cell. Empty for a row.
   * @param row the tags on the row
   * @param cells for a row: the tags in each of its cells, in order. Empty for a cell.
   * @param table the tags on its table
   * @param occurrence the tags of the occurrence that holds the table, outside its tables
   */
  @ValueObject
  record Facts(
      List<Tag> cell, List<Tag> row, List<List<Tag>> cells, List<Tag> table, List<Tag> occurrence) {
    public Facts {
      cell = List.copyOf(cell);
      row = List.copyOf(row);
      cells = List.copyOf(cells);
      table = List.copyOf(table);
      occurrence = List.copyOf(occurrence);
    }

    /** Returns the tags of the tagged cells of the row if all of them have the same tags. */
    List<Tag> common() {
      var tagged = cells.stream().filter(tags -> !tags.isEmpty()).distinct().toList();
      return tagged.size() == 1 ? tagged.getFirst() : List.of();
    }
  }

  /** The own tags of a cell are the tags in the cell. */
  @Order(10)
  final class TheTagsInTheCell implements TagsOfACellAndARow {
    @Override
    public boolean supports(Facts facts) {
      return !facts.cell().isEmpty();
    }

    @Override
    public List<Tag> answer(Facts facts) {
      return facts.cell();
    }
  }

  /** The own tags of a row are the tags on the row. */
  @Order(20)
  final class TheTagsOnTheRow implements TagsOfACellAndARow {
    @Override
    public boolean supports(Facts facts) {
      return !facts.row().isEmpty();
    }

    @Override
    public List<Tag> answer(Facts facts) {
      return facts.row();
    }
  }

  /** A row without tags on it takes its cells' tags if all tagged cells have the same tags. */
  @Order(30)
  final class TheSameTagsInEachTaggedCell implements TagsOfACellAndARow {
    @Override
    public boolean supports(Facts facts) {
      return !facts.common().isEmpty();
    }

    @Override
    public List<Tag> answer(Facts facts) {
      return facts.common();
    }
  }

  /** Else the tags on its table. */
  @Order(40)
  final class TheTagsOnTheTable implements TagsOfACellAndARow {
    @Override
    public boolean supports(Facts facts) {
      return !facts.table().isEmpty();
    }

    @Override
    public List<Tag> answer(Facts facts) {
      return facts.table();
    }
  }

  /**
   * Else the tags of the occurrence that holds the table: the tags of its words outside its tables.
   */
  @Order(50)
  final class TheTagsOfTheOccurrence implements TagsOfACellAndARow {
    @Override
    public List<Tag> answer(Facts facts) {
      return facts.occurrence();
    }
  }
}
