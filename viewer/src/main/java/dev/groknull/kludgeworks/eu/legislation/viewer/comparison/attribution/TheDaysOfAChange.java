// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The days that can give the date of the change that an act made at an occurrence: the days of a
 * part ({@link TheDaysOfAPart}), else the days of Cellar that are not stale ({@link
 * AStaleDayOfCellar}).
 */
final class TheDaysOfAChange {

  private TheDaysOfAChange() {}

  /**
   * The answer is empty if the sidenote does not name the act for a part.
   *
   * {@snippet
   *  lang="properties" file="comparison/when-a-change-applies.feature" region="the-days-of-a-part"}
   */
  record TheDaysOfAPart(boolean forAPart, List<ActDate> datesOfTheAct, Version from, Version to)
      implements Rule<Optional<Set<LocalDate>>> {
    TheDaysOfAPart {
      datesOfTheAct = List.copyOf(datesOfTheAct);
    }

    @Override
    public Optional<Set<LocalDate>> answer() {
      if (!forAPart) {
        return Optional.empty();
      }
      return Optional.of(
          datesOfTheAct.stream()
              .map(ActDate::date)
              .filter(Objects::nonNull)
              .filter(day -> day.isAfter(from.date()) && !day.isAfter(to.date()))
              .collect(Collectors.toSet()));
    }
  }

  /**
   * A day of Cellar that is not after the earlier text is stale, because the earlier text does not
   * have the change. So the change does not apply from that day.
   *
   * <p>The answer is the days of Cellar for the change that are not stale.
   *
   * {@snippet
   *  lang="properties" file="comparison/when-a-change-applies.feature" region="a-stale-day-of-cellar"
   * }
   */
  record AStaleDayOfCellar(ActIdentifier amending, List<Amendment> amendments, Version from)
      implements Rule<Set<LocalDate>> {
    AStaleDayOfCellar {
      amendments = List.copyOf(amendments);
    }

    @Override
    public Set<LocalDate> answer() {
      return amendments.stream()
          .filter(amendment -> amendment.act().equals(amending))
          .map(Amendment::from)
          .filter(Objects::nonNull)
          .filter(day -> day.isAfter(from.date()))
          .collect(Collectors.toSet());
    }
  }
}
