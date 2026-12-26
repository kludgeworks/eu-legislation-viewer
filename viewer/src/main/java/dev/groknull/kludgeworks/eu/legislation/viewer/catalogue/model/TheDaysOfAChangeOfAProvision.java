// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Which days give the state of a change in the history of a provision. The first case that is true
 * gives the answer: the days that Cellar gives for places. With no day, the change has the state of
 * its act as a whole. The facts are one entry of the history of a provision ({@link
 * ProvisionHistory}).
 *
 * {@snippet
 *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-days-of-a-change-of-a-provision"
 * }
 *
 * @param change a change that Cellar annotates. Null for a deletion or a tag.
 * @param deletion an act that deleted a deleted provision that the text keeps, with no change at
 *     it. Null for a change or a tag.
 */
public record TheDaysOfAChangeOfAProvision(
    @Nullable Amendment change, ProvisionHistory.@Nullable Deletion deletion)
    implements Rule<Set<LocalDate>> {

  @Override
  public Set<LocalDate> answer() {
    if (change != null) {
      return ActDates.days(change);
    }
    if (deletion != null) {
      return deletion.around().stream()
          .flatMap(each -> ActDates.days(each).stream())
          .collect(Collectors.toUnmodifiableSet());
    }
    return Set.of();
  }
}
