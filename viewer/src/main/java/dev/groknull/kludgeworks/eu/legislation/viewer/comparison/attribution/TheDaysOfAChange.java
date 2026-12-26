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
 * AStaleDayOfCellar}). The metarule {@link WhenAChangeApplies} asks them in that order.
 */
final class TheDaysOfAChange {

  private TheDaysOfAChange() {}

  /**
   * The sidenote can name an act for a part of it that starts to apply between the two texts. Then
   * only the dates of the act after the earlier day, up to and on the later day, can give the date
   * of the change. The answer is empty if the sidenote does not name the act for a part.
   *
   * @param forAPart whether the sidenote names the act for a part of it
   * @param datesOfTheAct the dates of the act
   * @param from the version of the earlier text
   * @param to the version of the later text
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
   * Cellar can give a day for the change at the occurrence. That day can give the date only if it
   * is after the earlier text. A day that is not after it is stale: the earlier text does not have
   * the change, so the change does not apply from that day.
   *
   * <p>The answer is the days of Cellar for the change that are not stale.
   *
   * @param amending the act that made the change
   * @param amendments Cellar's amendments of the occurrence
   * @param from the version of the earlier text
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
