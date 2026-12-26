// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies.WholeAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The rules that give the days of an act, or of one change, that the rules of the state on a day
 * compare a day with ({@link TheStateOnADay.Days}). {@link DatesOfAnAct} asks them in sequence, and
 * gives each answer to the next rule as a fact.
 */
public final class TheDaysOfAnAct {

  private TheDaysOfAnAct() {}

  /**
   * Only an act on its own has an end of validity, the acts that repealed it, and a day from which
   * the whole act applies. One change that an amending act makes has none of them. For example, a
   * change of 2015/187 applies after the end of validity of 185/2010.
   *
   * @param itself whether it is the act on its own, not one change
   * @param whole from which day the whole act, or the amending act, applies
   * @param endOfValidity the end of validity of the act on its own, or null
   * @param repealedBy the acts that repealed the act on its own
   */
  record OnlyAnActOnItsOwnEnds(
      boolean itself,
      WholeAct whole,
      @Nullable LocalDate endOfValidity,
      List<ActIdentifier> repealedBy)
      implements Rule<OnlyAnActOnItsOwnEnds.OnItsOwn> {
    OnlyAnActOnItsOwnEnds {
      repealedBy = List.copyOf(repealedBy);
    }

    /**
     * The facts that only an act on its own has.
     *
     * @param itself whether it is the act on its own
     * @param inFull the date from which the whole act applies, or null
     * @param endOfValidity the end of validity, or null
     * @param repealedBy the acts that repealed the act
     */
    @ValueObject
    record OnItsOwn(
        boolean itself,
        @Nullable ActDate inFull,
        @Nullable LocalDate endOfValidity,
        List<ActIdentifier> repealedBy) {
      OnItsOwn {
        repealedBy = List.copyOf(repealedBy);
      }
    }

    @Override
    public OnItsOwn answer() {
      return itself
          ? new OnItsOwn(true, whole.from().orElse(null), endOfValidity, repealedBy)
          : new OnItsOwn(false, null, null, List.of());
    }
  }

  /**
   * A date of the act that has no day, and that is not its entry into force, is one more day from
   * which a part of the act can apply. Cellar does not give that day. For example, 2021/1134.
   *
   * @param dates the dates of the act
   */
  record OneMoreDay(List<ActDate> dates) implements Rule<Boolean> {
    OneMoreDay {
      dates = List.copyOf(dates);
    }

    @Override
    public Boolean answer() {
      return dates.stream()
          .anyMatch(date -> date.kind() != ActDate.Kind.ENTRY_INTO_FORCE && date.date() == null);
    }
  }

  /**
   * The entry into force of an act is the earliest of its dates of entry into force that has a day.
   * For example, 610/2013 enters into force on 19 July 2013.
   *
   * @param dates the dates of the act
   */
  record TheEarliestEntryIntoForce(List<ActDate> dates) implements Rule<Optional<LocalDate>> {
    TheEarliestEntryIntoForce {
      dates = List.copyOf(dates);
    }

    @Override
    public Optional<LocalDate> answer() {
      return dates.stream()
          .filter(date -> date.kind() == ActDate.Kind.ENTRY_INTO_FORCE)
          .map(ActDate::date)
          .filter(Objects::nonNull)
          .min(Comparator.naturalOrder());
    }
  }

  /**
   * Which are the first and the last day from which it can apply. The first case that is true gives
   * the answer.
   *
   * @param dates the dates of the act
   * @param applying when the act, or the change, applies, or null
   * @param inFull the date from which the whole act applies, for the act on its own, or null
   * @param oneMoreDay whether a clause sets one more day that Cellar does not give
   */
  record TheFirstAndTheLastDay(
      List<ActDate> dates,
      @Nullable Applying applying,
      @Nullable ActDate inFull,
      boolean oneMoreDay)
      implements Rule<TheFirstAndTheLastDay.Days> {

    TheFirstAndTheLastDay {
      dates = List.copyOf(dates);
    }

    /**
     * The first and the last day from which it can apply, and the day from which a part applies.
     *
     * @param first the first day, or null
     * @param last the last day, or null
     * @param part the first date for a part before the day for the whole act, or null
     */
    @ValueObject
    record Days(@Nullable LocalDate first, @Nullable LocalDate last, @Nullable LocalDate part) {}

    @Override
    public Days answer() {
      // For an act on its own with a day for the whole act, that day is the first and the last day.
      // A part applies from its first date for a part before that day. For example, 2018/1862.
      var whole = inFull == null ? null : inFull.date();
      if (whole != null) {
        var part =
            dates.stream()
                .filter(ActDate::forPart)
                .map(ActDate::date)
                .filter(Objects::nonNull)
                .filter(day -> day.isBefore(whole))
                .min(Comparator.naturalOrder())
                .orElse(null);
        return new Days(whole, whole, part);
      }
      return switch (applying) {
        // It applies from one day: that day is the first and the last day, also if a clause sets
        // one more day. For example, the change of 2021/1134 at Article 45 of 767/2008.
        case Applying.From from -> new Days(from.day(), from.day(), null);
        // It applies from more than one day: the first of them is the first day. The last of them
        // is the last day, if no clause sets one more day. For example, the change of 2019/878 at
        // Article 10 of Directive 2013/36.
        case Applying.FromMoreThanOneDay more ->
            new Days(more.first(), oneMoreDay ? null : more.starts().getLast().day(), null);
        // Else it has no first and no last day. For example, the change of 2021/1133 at Article
        // 18a of 2018/1862.
        case null, default -> new Days(null, null, null);
      };
    }
  }

  /**
   * An act on its own applies provisionally from the first of its dates of provisional application
   * for the whole act. A change applies provisionally from the day that Cellar gives for it, if a
   * date of provisional application of the act, for the whole act or for a part, is on that day.
   * For example, 22026A00184 from 1 May 2026. The answer is that date, or none.
   *
   * @param dates the dates of the act
   * @param forTheWholeAct the dates that are for the whole act
   * @param applying when the act, or the change, applies, or null
   * @param itself whether it is the act on its own
   */
  record TheDayOfProvisionalApplication(
      List<ActDate> dates,
      List<ActDate> forTheWholeAct,
      @Nullable Applying applying,
      boolean itself)
      implements Rule<Optional<ActDate>> {

    TheDayOfProvisionalApplication {
      dates = List.copyOf(dates);
      forTheWholeAct = List.copyOf(forTheWholeAct);
    }

    @Override
    public Optional<ActDate> answer() {
      var provisional =
          (itself ? forTheWholeAct : dates)
              .stream()
                  .filter(ActDate::provisional)
                  .filter(date -> date.date() != null)
                  .sorted(Comparator.comparing(date -> Objects.requireNonNull(date.date())));
      if (itself) {
        return provisional.findFirst();
      }
      return applying instanceof Applying.From one
          ? provisional.filter(date -> one.day().equals(date.date())).findFirst()
          : Optional.empty();
    }
  }

  /**
   * The data does not tell if a change applies provisionally, if Cellar gives no one day for it and
   * the act has a date of provisional application. The first of these dates is the first day from
   * which the act applies provisionally. For example, 22014A0611(01) from 12 April 2014. The answer
   * is that day, or none.
   *
   * @param dates the dates of the act
   * @param applying when the change applies, or null
   * @param itself whether it is the act on its own
   */
  record ProvisionalInPart(List<ActDate> dates, @Nullable Applying applying, boolean itself)
      implements Rule<Optional<LocalDate>> {

    ProvisionalInPart {
      dates = List.copyOf(dates);
    }

    @Override
    public Optional<LocalDate> answer() {
      if (itself || applying instanceof Applying.From) {
        return Optional.empty();
      }
      return dates.stream()
          .filter(ActDate::provisional)
          .map(ActDate::date)
          .filter(Objects::nonNull)
          .min(Comparator.naturalOrder());
    }
  }
}
