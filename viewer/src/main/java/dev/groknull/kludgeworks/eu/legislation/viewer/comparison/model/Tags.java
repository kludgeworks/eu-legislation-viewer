// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.rules.BusinessRule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Occurrences.Occurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/**
 * The tags of an occurrence, as a difference names them. The content module reads the tags of a
 * text and gives each occurrence its tags ({@link Tagging#tagsOf}). This class gives a deleted
 * occurrence the tags of the act that deleted it, by the rule of the comparison.
 */
final class Tags {
  private Tags() {}

  /**
   * Returns the tags of {@code occurrence}, in {@code occurrences} ({@link Tagging#tagsOf}). The
   * tags of an occurrence around it name that occurrence in {@code in}.
   */
  static List<Difference.Tag> of(Occurrence occurrence, Occurrences occurrences) {
    return of(occurrence, occurrences, false);
  }

  /**
   * Returns the tags of {@code occurrence}, in {@code occurrences}, as {@link #of(Occurrence,
   * Occurrences)} does. If {@code outsideTables} is true, the tags in its tables are not its own:
   * the cells and the rows of a table that differs have their own tags ({@link
   * WhoMadeAChange#tagsOfACellAndARow}).
   */
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "the-line-of-an-occurrence",
      revision = 2)
  static List<Difference.Tag> of(
      Occurrence occurrence, Occurrences occurrences, boolean outsideTables) {
    var found =
        outsideTables
            ? occurrences.tags().tagsOutsideTables(occurrence.eId())
            : occurrences.tags().tagsOf(occurrence.eId());
    return found.tags().stream().map(tag -> tag(tag, found.takenFrom())).distinct().toList();
  }

  /**
   * Returns the tags of the act that deleted {@code occurrence} of the earlier text ({@link
   * WhoMadeAChange#whoDeletedAnOccurrence}). The later text {@code after} tells which act it was.
   * The element of the occurrence was in the occurrence that {@code in} is in the later text.
   * {@code in} is null for an outermost occurrence. The occurrences around it are those of the
   * later text ({@link Occurrences#around}): for a level of an annex that legal-text keeps flat,
   * the levels that hold it, nearest first. The tags of an occurrence around it name that
   * occurrence in {@code in}.
   */
  static List<Difference.Tag> deleted(
      Occurrence occurrence, Occurrences after, @Nullable Occurrence in) {
    var replaced = new ArrayList<List<Difference.Tag>>();
    for (var enclosing = after.around(occurrence.eId(), in == null ? null : in.eId());
        enclosing != null;
        enclosing = after.around(enclosing.eId(), enclosing.parent())) {
      replaced.add(
          tags(
              enclosing.eId(),
              after.tags(),
              tag -> tag.whole() && tag.modification() == Modification.REPLACED,
              enclosing.eId()));
    }
    var kept = after.tags().deletedOccurrences().get(occurrence.eId());
    return WhoMadeAChange.whoDeletedAnOccurrence(
        kept == null ? null : kept.stream().map(tag -> tag(tag, null)).distinct().toList(),
        replaced,
        List.of(),
        List.of());
  }

  /**
   * Returns the own tags of the occurrence {@code eId} in {@code tagging} that {@code which}
   * accepts, each once and in order. They name the occurrence {@code in}.
   */
  private static List<Difference.Tag> tags(
      String eId, Tagging tagging, Predicate<Tag> which, @Nullable String in) {
    return tagging.occurrences().getOrDefault(eId, List.of()).stream()
        .filter(which)
        .map(tag -> tag(tag, in))
        .distinct()
        .toList();
  }

  private static Difference.Tag tag(Tag tag, @Nullable String in) {
    return new Difference.Tag(tag.act(), tag.modification(), in);
  }
}
