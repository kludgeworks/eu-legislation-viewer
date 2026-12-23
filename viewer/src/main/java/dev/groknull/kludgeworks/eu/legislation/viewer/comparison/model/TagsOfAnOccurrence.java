// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoDeletedAnOccurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Occurrences.Occurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Tags.TheLineOfAnOccurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.plugin.core.PluginRegistry;

/**
 * Asks the rules of the tags of an occurrence, as a difference names them: the tags on the line of
 * an occurrence, and the tags that tell which act deleted an occurrence. It finds the facts that
 * the rules read. It decides nothing about the law.
 */
@Service
class TagsOfAnOccurrence {

  private final TheLineOfAnOccurrence line;
  private final PluginRegistry<WhoDeletedAnOccurrence, WhoDeletedAnOccurrence.Facts> deleted;

  TagsOfAnOccurrence(TheLineOfAnOccurrence line, List<WhoDeletedAnOccurrence> deleted) {
    this.line = line;
    this.deleted = PluginRegistry.of(deleted);
  }

  /**
   * Returns the tags of {@code occurrence}, in {@code occurrences} ({@link Tagging#tagsOf}). The
   * tags of an occurrence around it name that occurrence in {@code in}.
   */
  List<Difference.Tag> of(Occurrence occurrence, Occurrences occurrences) {
    return of(occurrence, occurrences, false);
  }

  /**
   * Returns the tags of {@code occurrence}, in {@code occurrences}, as {@link #of(Occurrence,
   * Occurrences)} does. If {@code outsideTables} is true, the tags in its tables are not its own.
   */
  List<Difference.Tag> of(Occurrence occurrence, Occurrences occurrences, boolean outsideTables) {
    return line.answer(new TheLineOfAnOccurrence.Facts(occurrence, occurrences, outsideTables));
  }

  /**
   * Returns the tags of the act that deleted {@code occurrence} of the earlier text. The later text
   * {@code after} tells which act it was. The element of the occurrence was in the occurrence that
   * {@code in} is in the later text. {@code in} is null for an outermost occurrence. The
   * occurrences around it are those of the later text ({@link Occurrences#around}): for a level of
   * an annex that legal-text keeps flat, the levels that hold it, nearest first. The tags of an
   * occurrence around it name that occurrence in {@code in}.
   */
  List<Difference.Tag> deleted(Occurrence occurrence, Occurrences after, @Nullable Occurrence in) {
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
    var facts =
        new WhoDeletedAnOccurrence.Facts(
            kept == null ? null : kept.stream().map(tag -> Tags.tag(tag, null)).distinct().toList(),
            replaced,
            List.of(),
            List.of());
    return deleted.getRequiredPluginFor(facts).answer(facts);
  }

  /**
   * Returns the own tags of the occurrence {@code eId} in {@code tagging} that {@code which}
   * accepts, each once and in order. They name the occurrence {@code in}.
   */
  private static List<Difference.Tag> tags(
      String eId, Tagging tagging, Predicate<Tag> which, @Nullable String in) {
    return tagging.occurrences().getOrDefault(eId, List.of()).stream()
        .filter(which)
        .map(tag -> Tags.tag(tag, in))
        .distinct()
        .toList();
  }
}
