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
 * A provision applies only from a day that the act can apply from: one of its dates. Its entry into
 * force alone does not count if the whole act applies from another day, or from a day that Cellar
 * does not know. It counts if the act applies provisionally in part: the provisions that do not
 * apply provisionally apply from the entry into force. For example, 22005A0210(01) from 1 November
 * 2005. The answer is the days that a provision of the act can apply from.
 *
 * @param dates the dates of the act
 * @param whole from which day the whole act applies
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
