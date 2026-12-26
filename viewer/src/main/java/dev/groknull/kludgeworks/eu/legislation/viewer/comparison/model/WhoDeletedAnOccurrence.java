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
 * @param ofTheKeptDeletion the tags of the kept deletion. Null if the later text does not keep the
 *     occurrence.
 * @param around the occurrences around it in the later text, the nearest first. Empty for a row or
 *     a cell.
 * @param ofTheTable for a row or a cell: the tags of its table. Empty for an occurrence.
 * @param tableInTheLaterText whether the later text has the table of the row or the cell
 * @param ofTheOccurrence for a row or a cell: the tags of the occurrence that holds its table, in
 *     the later text. Empty for an occurrence.
 */
public record WhoDeletedAnOccurrence(
    @Nullable List<Tag> ofTheKeptDeletion,
    List<Around> around,
    List<Tag> ofTheTable,
    boolean tableInTheLaterText,
    List<Tag> ofTheOccurrence)
    implements Rule<List<Tag>> {
  public WhoDeletedAnOccurrence {
    ofTheKeptDeletion = ofTheKeptDeletion == null ? null : List.copyOf(ofTheKeptDeletion);
    around = List.copyOf(around);
    ofTheTable = List.copyOf(ofTheTable);
    ofTheOccurrence = List.copyOf(ofTheOccurrence);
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
    // The tag of the kept deletion, if the later text keeps the occurrence.
    if (ofTheKeptDeletion != null) {
      return ofTheKeptDeletion;
    }
    // Else the tag of an act that replaced the whole occurrence around it: the nearest such
    // occurrence.
    var replaced =
        around.stream()
            .map(WhoDeletedAnOccurrence::replacedWhole)
            .filter(tags -> !tags.isEmpty())
            .findFirst();
    if (replaced.isPresent()) {
      return replaced.orElseThrow();
    }
    // For a row or a cell: the tags of its table in the later text.
    if (tableInTheLaterText && !ofTheTable.isEmpty()) {
      return ofTheTable;
    }
    // Else the tags of the occurrence that holds its table.
    return ofTheOccurrence;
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
