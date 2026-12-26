// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.List;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The later text does not have a deleted occurrence, so the occurrence has no tags of its own that
 * tell which act deleted it. Other tags can tell it. If none of them applies, no tag names the act.
 * The same applies to a deleted row or cell of a table. The earlier text tags it with the acts that
 * made it, not with the act that deleted it. The answer is the tags that tell which act deleted it.
 * The first rule that applies gives the answer.
 *
 * @param deleted the deleted occurrence, or the deleted row or cell
 */
public record WhoDeletedAnOccurrence(Deleted deleted) implements Rule<List<Tag>> {

  /** What was deleted: an occurrence, or a row or a cell of a table. */
  public sealed interface Deleted {}

  /**
   * A deleted occurrence.
   *
   * @param ofTheKeptDeletion the tags of the kept deletion. Null if the later text does not keep
   *     the occurrence.
   * @param around the occurrences around it in the later text, the nearest first
   */
  @ValueObject
  public record AnOccurrence(@Nullable List<Tag> ofTheKeptDeletion, List<Around> around)
      implements Deleted {
    public AnOccurrence {
      ofTheKeptDeletion = ofTheKeptDeletion == null ? null : List.copyOf(ofTheKeptDeletion);
      around = List.copyOf(around);
    }
  }

  /**
   * A deleted row or cell of a table.
   *
   * @param ofTheTable the tags of its table
   * @param tableInTheLaterText whether the later text has the table of the row or the cell
   * @param ofTheOccurrence the tags of the occurrence that holds its table, in the later text
   */
  @ValueObject
  public record ARowOrACell(
      List<Tag> ofTheTable, boolean tableInTheLaterText, List<Tag> ofTheOccurrence)
      implements Deleted {
    public ARowOrACell {
      ofTheTable = List.copyOf(ofTheTable);
      ofTheOccurrence = List.copyOf(ofTheOccurrence);
    }
  }

  /**
   * An occurrence around the deleted occurrence, in the later text.
   *
   * @param eId its eId
   * @param tags its own tags
   */
  @ValueObject
  public record Around(
      String eId, List<dev.groknull.kludgeworks.eu.legislation.viewer.content.Tag> tags) {
    public Around {
      tags = List.copyOf(tags);
    }
  }

  @Override
  public List<Tag> answer() {
    return switch (deleted) {
      case AnOccurrence occurrence -> ofAnOccurrence(occurrence);
      case ARowOrACell rowOrCell -> ofARowOrACell(rowOrCell);
    };
  }

  private static List<Tag> ofAnOccurrence(AnOccurrence occurrence) {
    // The tag of the kept deletion, if the later text keeps the occurrence.
    if (occurrence.ofTheKeptDeletion() != null) {
      return occurrence.ofTheKeptDeletion();
    }
    // Else the tag of an act that replaced the whole occurrence around it: the nearest such
    // occurrence. Else no tag names the act.
    return occurrence.around().stream()
        .map(WhoDeletedAnOccurrence::replacedWhole)
        .filter(tags -> !tags.isEmpty())
        .findFirst()
        .orElseGet(List::of);
  }

  private static List<Tag> ofARowOrACell(ARowOrACell rowOrCell) {
    // The tags of its table in the later text.
    if (rowOrCell.tableInTheLaterText() && !rowOrCell.ofTheTable().isEmpty()) {
      return rowOrCell.ofTheTable();
    }
    // Else the tags of the occurrence that holds its table.
    return rowOrCell.ofTheOccurrence();
  }

  /** Returns the tags that say that an act replaced {@code around} whole, each one time. */
  private static List<Tag> replacedWhole(Around around) {
    return around.tags().stream()
        .filter(tag -> tag.whole() && tag.modification() == Modification.REPLACED)
        .map(tag -> new Tag(tag.act(), tag.modification(), around.eId()))
        .distinct()
        .toList();
  }
}
