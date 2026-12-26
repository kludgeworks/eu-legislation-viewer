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
 * @param change a change that Cellar annotates. Null for a deletion or a tag.
 * @param deletion an act that deleted a deleted provision that the text keeps, with no change at
 *     it. Null for a change or a tag.
 */
public record TheDaysOfAChangeOfAProvision(
    @Nullable Amendment change, ProvisionHistory.@Nullable Deletion deletion)
    implements Rule<Set<LocalDate>> {

  @Override
  public Set<LocalDate> answer() {
    // A change that Cellar annotates: the days that Cellar gives for its place.
    if (change != null) {
      return ActDates.days(change);
    }
    // A deletion that Cellar does not annotate at the deleted provision: the days that Cellar gives
    // for the changes of its act at the provisions that hold it.
    if (deletion != null) {
      return deletion.around().stream()
          .flatMap(each -> ActDates.days(each).stream())
          .collect(Collectors.toUnmodifiableSet());
    }
    // An act that the text tags the provision with, and that has no change there: no day.
    return Set.of();
  }
}
