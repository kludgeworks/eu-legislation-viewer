// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies.WholeAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The answer is the days that a provision of the act can apply from.
 *
 * {@snippet
 *  lang="properties" file="catalogue/when-an-act-applies.feature" region="a-day-the-act-can-apply-from"
 * }
 */
public record ADayTheActCanApplyFrom(List<ActDate> dates, WholeAct whole)
    implements Rule<Set<LocalDate>> {

  public ADayTheActCanApplyFrom {
    dates = List.copyOf(dates);
  }

  @Override
  public Set<LocalDate> answer() {
    var wholeDay = whole.from().map(ActDate::date);
    var provisional = dates.stream().anyMatch(ActDate::provisional);
    return dates.stream()
        .map(ActDate::date)
        .filter(Objects::nonNull)
        .filter(day ->
            wholeDay.equals(Optional.of(day))
                || provisional
                || dates.stream()
                    .anyMatch(date ->
                        day.equals(date.date()) && date.kind() != ActDate.Kind.ENTRY_INTO_FORCE))
        .collect(Collectors.toUnmodifiableSet());
  }
}
