// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue.model;

import dev.kludgeworks.eulaw.catalogue.ActDate;
import dev.kludgeworks.eulaw.rules.Rule;
import java.util.List;

/**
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
