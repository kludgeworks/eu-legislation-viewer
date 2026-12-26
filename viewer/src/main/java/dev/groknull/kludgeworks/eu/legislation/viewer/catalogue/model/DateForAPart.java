// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.List;

/**
 * The answer is the dates that are for the whole act.
 *
 * {@snippet lang="properties" file="catalogue/when-an-act-applies.feature" region="date-for-a-part"
 * }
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
