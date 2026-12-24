// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.core.annotation.Order;

/**
 * The days that can give the date of the change that an act made at an occurrence. The first rule
 * that applies gives the answer: the days of a part, else the days of Cellar that are not stale.
 */
@Kludgement(group = RuleGroup.WHEN_A_CHANGE_APPLIES)
interface TheDaysOfAChange extends Rule<TheDaysOfAChange.Facts, Set<LocalDate>> {

  /**
   * The facts that the rules read.
   *
   * @param forAPart whether the sidenote names the act for a part of it
   * @param amending the act that made the change
   * @param datesOfTheAct the dates of the act
   * @param amendments Cellar's amendments of the occurrence
   * @param from the version of the earlier text
   * @param to the version of the later text
   */
  @ValueObject
  record Facts(
      boolean forAPart,
      ActIdentifier amending,
      List<ActDate> datesOfTheAct,
      List<Amendment> amendments,
      Version from,
      Version to) {
    public Facts {
      datesOfTheAct = List.copyOf(datesOfTheAct);
      amendments = List.copyOf(amendments);
    }
  }

  /**
   * The sidenote can name an act for a part of it that starts to apply between the two texts. Then
   * only the dates of the act after the earlier day, up to and on the later day, can give the date
   * of the change.
   */
  @Order(10)
  @Kludgement(name = "the-days-of-a-part")
  final class TheDaysOfAPart implements TheDaysOfAChange {
    @Override
    public boolean supports(Facts facts) {
      return facts.forAPart();
    }

    @Override
    public Set<LocalDate> answer(Facts facts) {
      return facts.datesOfTheAct().stream()
          .map(ActDate::date)
          .filter(Objects::nonNull)
          .filter(day -> day.isAfter(facts.from().date()) && !day.isAfter(facts.to().date()))
          .collect(Collectors.toSet());
    }
  }

  /**
   * Cellar can give a day for the change at the occurrence. That day can give the date only if it
   * is after the earlier text. A day that is not after it is stale: the earlier text does not have
   * the change, so the change does not apply from that day.
   *
   * <p>The answer is the days of Cellar for the change that are not stale.
   */
  @Order(20)
  @Kludgement(name = "a-stale-day-of-cellar")
  final class AStaleDayOfCellar implements TheDaysOfAChange {
    @Override
    public Set<LocalDate> answer(Facts facts) {
      return facts.amendments().stream()
          .filter(amendment -> amendment.act().equals(facts.amending()))
          .map(Amendment::from)
          .filter(Objects::nonNull)
          .filter(day -> day.isAfter(facts.from().date()))
          .collect(Collectors.toSet());
    }
  }
}
