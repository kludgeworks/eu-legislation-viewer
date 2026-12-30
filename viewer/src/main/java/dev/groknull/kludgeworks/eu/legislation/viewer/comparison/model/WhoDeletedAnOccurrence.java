// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The earlier text tags a deleted occurrence with the acts that made it, not with the act that
 * deleted it.
 *
 * {@snippet
 *  lang="properties" file="comparison/who-made-a-change.feature" region="who-deleted-an-occurrence"
 * }
 */
public record WhoDeletedAnOccurrence(Deleted deleted) implements Rule<List<Tag>> {

  /** What was deleted: an occurrence, or a row or a cell of a table. */
  public sealed interface Deleted {}

  /**
   * A deleted occurrence.
   *
   * @param ofTheKeptDeletion the tags of the kept deletion. Null if the later text does not keep
   *     the occurrence.
   */
  @ValueObject
  public record AnOccurrence(@Nullable List<Tag> ofTheKeptDeletion, List<Around> around)
      implements Deleted {
    public AnOccurrence {
      if (ofTheKeptDeletion != null) {
        ofTheKeptDeletion = List.copyOf(ofTheKeptDeletion);
      }
      around = List.copyOf(around);
    }

    @Override
    public @Nullable List<Tag> ofTheKeptDeletion() {
      return Optional.ofNullable(ofTheKeptDeletion).map(Collections::unmodifiableList).orElse(null);
    }
  }

  /**
   * A deleted row or cell of a table.
   *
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

  /** An occurrence around the deleted occurrence, in the later text. */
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
    var kept = occurrence.ofTheKeptDeletion();
    if (kept != null) {
      return kept;
    }
    return occurrence.around().stream()
        .map(WhoDeletedAnOccurrence::replacedWhole)
        .filter(tags -> !tags.isEmpty())
        .findFirst()
        .orElseGet(List::of);
  }

  private static List<Tag> ofARowOrACell(ARowOrACell rowOrCell) {
    if (rowOrCell.tableInTheLaterText() && !rowOrCell.ofTheTable().isEmpty()) {
      return rowOrCell.ofTheTable();
    }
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
