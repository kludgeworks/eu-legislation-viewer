// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import java.util.List;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.Order;

/**
 * The later text does not have a deleted occurrence, so the occurrence has no tags of its own that
 * tell which act deleted it. Other tags can tell it. If none of them applies, no tag names the act.
 * The same applies to a deleted row or cell of a table. The earlier text tags it with the acts that
 * made it, not with the act that deleted it. The answer is the tags that tell which act deleted it.
 * The first rule that applies gives the answer.
 */
@Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "who-deleted-an-occurrence")
public interface WhoDeletedAnOccurrence extends Rule<WhoDeletedAnOccurrence.Facts, List<Tag>> {

  /**
   * The facts that the rules read.
   *
   * @param ofTheKeptDeletion the tags of the kept deletion. Null if the later text does not keep
   *     the occurrence.
   * @param around the occurrences around it in the later text, the nearest first. Empty for a row
   *     or a cell.
   * @param ofTheTable for a row or a cell: the tags of its table. Empty for an occurrence.
   * @param tableInTheLaterText whether the later text has the table of the row or the cell
   * @param ofTheOccurrence for a row or a cell: the tags of the occurrence that holds its table, in
   *     the later text. Empty for an occurrence.
   */
  @ValueObject
  record Facts(
      @Nullable List<Tag> ofTheKeptDeletion,
      List<Around> around,
      List<Tag> ofTheTable,
      boolean tableInTheLaterText,
      List<Tag> ofTheOccurrence) {
    public Facts {
      ofTheKeptDeletion = ofTheKeptDeletion == null ? null : List.copyOf(ofTheKeptDeletion);
      around = List.copyOf(around);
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
  record Around(String eId, List<dev.groknull.kludgeworks.eu.legislation.viewer.content.Tag> tags) {
    public Around {
      tags = List.copyOf(tags);
    }
  }

  /** The tag of the kept deletion, if the later text keeps the occurrence. */
  @Order(10)
  final class TheKeptDeletion implements WhoDeletedAnOccurrence {
    @Override
    public boolean supports(Facts facts) {
      return facts.ofTheKeptDeletion() != null;
    }

    @Override
    public List<Tag> answer(Facts facts) {
      var kept = facts.ofTheKeptDeletion();
      return kept == null ? List.of() : kept;
    }
  }

  /**
   * Else the tag of an act that replaced the whole occurrence around it: the nearest such
   * occurrence.
   */
  @Order(20)
  final class AReplacementAround implements WhoDeletedAnOccurrence {
    @Override
    public boolean supports(Facts facts) {
      return !answer(facts).isEmpty();
    }

    @Override
    public List<Tag> answer(Facts facts) {
      return facts.around().stream()
          .map(AReplacementAround::replacedWhole)
          .filter(tags -> !tags.isEmpty())
          .findFirst()
          .orElseGet(List::of);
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

  /** For a row or a cell: the tags of its table in the later text. */
  @Order(30)
  final class TheTable implements WhoDeletedAnOccurrence {
    @Override
    public boolean supports(Facts facts) {
      return facts.tableInTheLaterText() && !facts.ofTheTable().isEmpty();
    }

    @Override
    public List<Tag> answer(Facts facts) {
      return facts.ofTheTable();
    }
  }

  /** Else the tags of the occurrence that holds its table. */
  @Order(40)
  final class TheOccurrenceOfTheTable implements WhoDeletedAnOccurrence {
    @Override
    public List<Tag> answer(Facts facts) {
      return facts.ofTheOccurrence();
    }
  }
}
