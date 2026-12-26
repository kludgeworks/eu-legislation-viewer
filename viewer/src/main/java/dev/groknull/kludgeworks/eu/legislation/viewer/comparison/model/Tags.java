// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Occurrences.Occurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The rule of the tags of an occurrence, as a difference names them. The content module reads the
 * tags of a text and gives each occurrence its tags ({@link Tagging#tagsOf}).
 */
final class Tags {
  private Tags() {}

  /**
   * If the tables of the occurrence differ, the tags in its tables are not tags of the occurrence.
   * The tags of an occurrence around it name that occurrence. The answer is the tags of the
   * occurrence, each one time.
   *
   * {@snippet
   *  lang="properties" file="comparison/who-made-a-change.feature" region="the-line-of-an-occurrence"
   * }
   *
   * @param outsideTables whether the tags in its tables are not its own
   */
  record TheLineOfAnOccurrence(
      Occurrence occurrence, Occurrences occurrences, boolean outsideTables)
      implements Rule<List<Difference.Tag>> {

    @Override
    public List<Difference.Tag> answer() {
      var eId = occurrence.eId();
      var tagging = occurrences.tags();
      var found = outsideTables ? tagging.tagsOutsideTables(eId) : tagging.tagsOf(eId);
      return found.tags().stream().map(tag -> tag(tag, found.takenFrom())).distinct().toList();
    }
  }

  /** Returns {@code tag} as a difference names it: of the occurrence {@code in}. */
  static Difference.Tag tag(Tag tag, @Nullable String in) {
    return new Difference.Tag(tag.act(), tag.modification(), in);
  }
}
