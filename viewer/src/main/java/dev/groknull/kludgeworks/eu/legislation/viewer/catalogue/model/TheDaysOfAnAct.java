// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies.WholeAct;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.Order;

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
   */
  @Kludgement(group = RuleGroup.THE_STATE_ON_A_DAY, name = "only-an-act-on-its-own-ends")
  static final class OnlyAnActOnItsOwnEnds
      implements Rule<OnlyAnActOnItsOwnEnds.Facts, OnlyAnActOnItsOwnEnds.OnItsOwn> {

    /**
     * The facts that the rule reads.
     *
     * @param itself the act on its own, or null for one change
     * @param whole from which day the whole act, or the amending act, applies
     */
    record Facts(@Nullable Act itself, WholeAct whole) {}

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
    public OnItsOwn answer(OnlyAnActOnItsOwnEnds.Facts facts) {
      var itself = facts.itself();
      return itself == null
          ? new OnItsOwn(false, null, null, List.of())
          : new OnItsOwn(
              true, facts.whole().from().orElse(null), itself.endOfValidity(), itself.repealedBy());
    }
  }

  /**
   * A date of the act that has no day, and that is not its entry into force, is one more day from
   * which a part of the act can apply. Cellar does not give that day. For example, 2021/1134. The
   * facts are the dates of the act.
   */
  @Kludgement(group = RuleGroup.THE_STATE_ON_A_DAY, name = "one-more-day")
  static final class OneMoreDay implements Rule<List<ActDate>, Boolean> {

    @Override
    public Boolean answer(List<ActDate> dates) {
      return dates.stream()
          .anyMatch(date -> date.kind() != ActDate.Kind.ENTRY_INTO_FORCE && date.date() == null);
    }
  }

  /**
   * The entry into force of an act is the earliest of its dates of entry into force that has a day.
   * For example, 610/2013 enters into force on 19 July 2013. The facts are the dates of the act.
   */
  @Kludgement(group = RuleGroup.THE_STATE_ON_A_DAY, name = "the-earliest-entry-into-force")
  static final class EarliestEntryIntoForce implements Rule<List<ActDate>, Optional<LocalDate>> {

    @Override
    public Optional<LocalDate> answer(List<ActDate> dates) {
      return dates.stream()
          .filter(date -> date.kind() == ActDate.Kind.ENTRY_INTO_FORCE)
          .map(ActDate::date)
          .filter(Objects::nonNull)
          .min(Comparator.naturalOrder());
    }
  }

  /**
   * The rule point "which are the first and the last day from which it can apply". Each case of the
   * rule is a class here. The first case that is true gives the answer.
   */
  @Kludgement(group = RuleGroup.THE_STATE_ON_A_DAY, name = "the-first-and-the-last-day")
  interface FirstAndLastDay extends Rule<FirstAndLastDay.Facts, FirstAndLastDay.Days> {

    /**
     * The facts that the cases read.
     *
     * @param dates the dates of the act
     * @param applying when the act, or the change, applies, or null
     * @param inFull the date from which the whole act applies, for the act on its own, or null
     * @param oneMoreDay whether a clause sets one more day that Cellar does not give
     */
    @ValueObject
    record Facts(
        List<ActDate> dates,
        @Nullable Applying applying,
        @Nullable ActDate inFull,
        boolean oneMoreDay) {
      public Facts {
        dates = List.copyOf(dates);
      }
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

    /**
     * For an act on its own with a day for the whole act, that day is the first and the last day. A
     * part applies from its first date for a part before that day. For example, 2018/1862.
     */
    @Order(10)
    final class WithADayForTheWholeAct implements FirstAndLastDay {
      private static @Nullable LocalDate whole(FirstAndLastDay.Facts facts) {
        var inFull = facts.inFull();
        return inFull == null ? null : inFull.date();
      }

      @Override
      public boolean supports(FirstAndLastDay.Facts facts) {
        return whole(facts) != null;
      }

      @Override
      public Days answer(FirstAndLastDay.Facts facts) {
        var whole = Objects.requireNonNull(whole(facts));
        var part =
            facts.dates().stream()
                .filter(ActDate::forPart)
                .map(ActDate::date)
                .filter(Objects::nonNull)
                .filter(day -> day.isBefore(whole))
                .min(Comparator.naturalOrder())
                .orElse(null);
        return new Days(whole, whole, part);
      }
    }

    /**
     * It applies from one day: that day is the first and the last day, also if a clause sets one
     * more day. For example, the change of 2021/1134 at Article 45 of 767/2008.
     */
    @Order(20)
    final class FromOneDay implements FirstAndLastDay {
      @Override
      public boolean supports(FirstAndLastDay.Facts facts) {
        return facts.applying() instanceof Applying.From;
      }

      @Override
      public Days answer(FirstAndLastDay.Facts facts) {
        var day = ((Applying.From) Objects.requireNonNull(facts.applying())).day();
        return new Days(day, day, null);
      }
    }

    /**
     * It applies from more than one day: the first of them is the first day. The last of them is
     * the last day, if no clause sets one more day. For example, the change of 2019/878 at Article
     * 10 of Directive 2013/36.
     */
    @Order(30)
    final class FromMoreThanOneDay implements FirstAndLastDay {
      @Override
      public boolean supports(FirstAndLastDay.Facts facts) {
        return facts.applying() instanceof Applying.FromMoreThanOneDay;
      }

      @Override
      public Days answer(FirstAndLastDay.Facts facts) {
        var more = (Applying.FromMoreThanOneDay) Objects.requireNonNull(facts.applying());
        return new Days(
            more.first(), facts.oneMoreDay() ? null : more.starts().getLast().day(), null);
      }
    }

    /**
     * Else it has no first and no last day. For example, the change of 2021/1133 at Article 18a of
     * 2018/1862.
     */
    @Order(40)
    final class NoDay implements FirstAndLastDay {
      @Override
      public Days answer(FirstAndLastDay.Facts facts) {
        return new Days(null, null, null);
      }
    }
  }

  /**
   * An act on its own applies provisionally from the first of its dates of provisional application
   * for the whole act. A change applies provisionally from the day that Cellar gives for it, if a
   * date of provisional application of the act, for the whole act or for a part, is on that day.
   * For example, 22026A00184 from 1 May 2026. The answer is that date, or none.
   */
  @Kludgement(group = RuleGroup.THE_STATE_ON_A_DAY, name = "the-day-of-provisional-application")
  static final class DayOfProvisionalApplication
      implements Rule<DayOfProvisionalApplication.Facts, Optional<ActDate>> {

    /**
     * The facts that the rule reads.
     *
     * @param dates the dates of the act
     * @param forTheWholeAct the dates that are for the whole act
     * @param applying when the act, or the change, applies, or null
     * @param itself whether it is the act on its own
     */
    @ValueObject
    record Facts(
        List<ActDate> dates,
        List<ActDate> forTheWholeAct,
        @Nullable Applying applying,
        boolean itself) {
      Facts {
        dates = List.copyOf(dates);
        forTheWholeAct = List.copyOf(forTheWholeAct);
      }
    }

    @Override
    public Optional<ActDate> answer(DayOfProvisionalApplication.Facts facts) {
      var provisional =
          (facts.itself() ? facts.forTheWholeAct() : facts.dates())
              .stream()
                  .filter(ActDate::provisional)
                  .filter(date -> date.date() != null)
                  .sorted(Comparator.comparing(date -> Objects.requireNonNull(date.date())));
      if (facts.itself()) {
        return provisional.findFirst();
      }
      return facts.applying() instanceof Applying.From one
          ? provisional.filter(date -> one.day().equals(date.date())).findFirst()
          : Optional.empty();
    }
  }

  /**
   * The data does not tell if a change applies provisionally, if Cellar gives no one day for it and
   * the act has a date of provisional application. The first of these dates is the first day from
   * which the act applies provisionally. For example, 22014A0611(01) from 12 April 2014. The answer
   * is that day, or none.
   */
  @Kludgement(group = RuleGroup.THE_STATE_ON_A_DAY, name = "provisional-in-part")
  static final class ProvisionalInPart
      implements Rule<ProvisionalInPart.Facts, Optional<LocalDate>> {

    /**
     * The facts that the rule reads.
     *
     * @param dates the dates of the act
     * @param applying when the change applies, or null
     * @param itself whether it is the act on its own
     */
    @ValueObject
    record Facts(List<ActDate> dates, @Nullable Applying applying, boolean itself) {
      Facts {
        dates = List.copyOf(dates);
      }
    }

    @Override
    public Optional<LocalDate> answer(ProvisionalInPart.Facts facts) {
      if (facts.itself() || facts.applying() instanceof Applying.From) {
        return Optional.empty();
      }
      return facts.dates().stream()
          .filter(ActDate::provisional)
          .map(ActDate::date)
          .filter(Objects::nonNull)
          .min(Comparator.naturalOrder());
    }
  }
}
