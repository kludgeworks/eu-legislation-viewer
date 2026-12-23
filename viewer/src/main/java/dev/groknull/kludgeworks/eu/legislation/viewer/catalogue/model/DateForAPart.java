// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import java.util.List;

/**
 * A date for a part is an exception for that part only: it is not a date of the whole act. For
 * example, 2021/255 enters into force on 11 March 2021, and only four of its points apply from
 * later dates. So it applies from 11 March 2021. The facts are the dates of the act. The answer is
 * the dates that are for the whole act.
 */
@Kludgement(group = RuleGroup.WHEN_AN_ACT_APPLIES, name = "date-for-a-part")
public final class DateForAPart implements Rule<List<ActDate>, List<ActDate>> {

  @Override
  public List<ActDate> answer(List<ActDate> dates) {
    return dates.stream().filter(date -> !date.forPart()).toList();
  }
}
