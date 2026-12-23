// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies.WholeAct;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * A provision applies only from a day that the act can apply from: one of its dates. Its entry into
 * force alone does not count if the whole act applies from another day, or from a day that Cellar
 * does not know. It counts if the act applies provisionally in part: the provisions that do not
 * apply provisionally apply from the entry into force. For example, 22005A0210(01) from 1 November
 * 2005. The answer is the days that a provision of the act can apply from.
 */
@Kludgement(group = RuleGroup.WHEN_AN_ACT_APPLIES, name = "a-day-the-act-can-apply-from")
public final class ADayTheActCanApplyFrom
    implements Rule<ADayTheActCanApplyFrom.Facts, Set<LocalDate>> {

  /**
   * The facts that the rule reads.
   *
   * @param dates the dates of the act
   * @param whole from which day the whole act applies
   */
  @ValueObject
  public record Facts(List<ActDate> dates, WholeAct whole) {
    public Facts {
      dates = List.copyOf(dates);
    }
  }

  @Override
  public Set<LocalDate> answer(Facts facts) {
    var dates = facts.dates();
    var wholeDay = facts.whole().from().map(ActDate::date);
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
