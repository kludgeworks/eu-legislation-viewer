// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Occurrences.Occurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import java.util.List;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The rule of the tags of an occurrence, as a difference names them. The content module reads the
 * tags of a text and gives each occurrence its tags ({@link Tagging#tagsOf}).
 */
final class Tags {
  private Tags() {}

  /**
   * The line of an occurrence names only the acts that changed its own words. An act that changed
   * only a cell or a row of its tables is on the line of that cell or row. So if the tables of the
   * occurrence differ, the tags in its tables are not tags of the occurrence. The tags of an
   * occurrence around it name that occurrence. The answer is the tags of the occurrence, each one
   * time.
   */
  @Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "the-line-of-an-occurrence")
  static final class TheLineOfAnOccurrence
      implements Rule<TheLineOfAnOccurrence.Facts, List<Difference.Tag>> {

    /**
     * The facts that the rule reads.
     *
     * @param occurrence the occurrence
     * @param occurrences the occurrences of its text
     * @param outsideTables whether the tags in its tables are not its own
     */
    @ValueObject
    record Facts(Occurrence occurrence, Occurrences occurrences, boolean outsideTables) {}

    @Override
    public List<Difference.Tag> answer(TheLineOfAnOccurrence.Facts facts) {
      var eId = facts.occurrence().eId();
      var tagging = facts.occurrences().tags();
      var found = facts.outsideTables() ? tagging.tagsOutsideTables(eId) : tagging.tagsOf(eId);
      return found.tags().stream().map(tag -> tag(tag, found.takenFrom())).distinct().toList();
    }
  }

  /** Returns {@code tag} as a difference names it: of the occurrence {@code in}. */
  static Difference.Tag tag(Tag tag, @Nullable String in) {
    return new Difference.Tag(tag.act(), tag.modification(), in);
  }
}
