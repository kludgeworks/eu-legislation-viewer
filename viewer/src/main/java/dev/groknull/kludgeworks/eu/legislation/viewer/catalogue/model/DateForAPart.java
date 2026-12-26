// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.List;

/**
 * A date for a part is an exception for that part only: it is not a date of the whole act. For
 * example, 2021/255 enters into force on 11 March 2021, and only four of its points apply from
 * later dates. So it applies from 11 March 2021. The answer is the dates that are for the whole
 * act.
 *
 * @param dates the dates of the act
 */
public record DateForAPart(List<ActDate> dates) implements Rule<List<ActDate>> {

  public DateForAPart {
    dates = List.copyOf(dates);
  }

  @Override
  public List<ActDate> answer() {
    return dates.stream().filter(date -> !date.forPart()).toList();
  }
}
