// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The rules of the feature "The neighbours of a difference". A rule reads facts and gives one new
 * fact. It does not call another rule: {@link WhenItApplies} asks the rules. A neighbour is an
 * occurrence near a difference that is the same in both texts. It has its tags as each occurrence
 * does ({@link dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging#tagsOf}).
 */
public final class Neighbours {

  private Neighbours() {}

  /**
   * Beside a neighbour, the Synopsis says what last made it as it is. That is the act that its tags
   * name and that the texts include last, up to the later text. A corrigendum corrects and does not
   * change the act, so it does not count. If no text up to the later text includes such an act, the
   * neighbour is as in the original act.
   *
   * <p>The answer is the tag of the act that last changed the neighbour, or that it is as in the
   * original act.
   */
  @Kludgement(group = RuleGroup.NEIGHBOURS, name = "last-change-of-a-neighbour")
  static final class LastChangeOfANeighbour
      implements Rule<LastChangeOfANeighbour.Facts, LastChangeOfANeighbour.Last> {

    /** What last made the neighbour as it is. */
    sealed interface Last {

      /**
       * The act of a tag of the neighbour.
       *
       * @param tag the tag of the act
       */
      @ValueObject
      record ByTag(Tag tag) implements Last {}

      /** The original act: the neighbour is as in it. */
      @ValueObject
      record AsAdopted() implements Last {}
    }

    /**
     * The facts that the rule reads.
     *
     * @param tags the tags of the neighbour
     * @param firstIncluded for each act of the tags, the day of the first text up to the later text
     *     that includes it. An act that no such text includes has no day.
     */
    @ValueObject
    record Facts(List<Tag> tags, Map<ActIdentifier, LocalDate> firstIncluded) {
      Facts {
        tags = List.copyOf(tags);
        firstIncluded = Map.copyOf(firstIncluded);
      }
    }

    @Override
    public Last answer(LastChangeOfANeighbour.Facts facts) {
      @Nullable Tag last = null;
      @Nullable LocalDate integrated = null;
      for (var tag : facts.tags()) {
        var each = new ActIdentifier(tag.act());
        var on = facts.firstIncluded().get(each);
        if (!each.corrigendum() && on != null && (integrated == null || on.isAfter(integrated))) {
          last = tag;
          integrated = on;
        }
      }
      return last == null ? new Last.AsAdopted() : new Last.ByTag(last);
    }
  }
}
