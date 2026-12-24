// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleForm;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies.WholeAct;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.core.annotation.Order;

/**
 * The rule point "from when does a change of an act apply". The date of a change comes from the
 * dates of the act that made it, not from the date of the text that first has the change. Each case
 * of the rule is a class here. The first case that is true for the act gives the date. No case is
 * true if Cellar has no dates of the act and the place does not have one day.
 */
@Kludgement(
    group = RuleGroup.WHEN_AN_ACT_APPLIES,
    name = "date-from-the-act",
    form = RuleForm.FIRST_OR_NONE)
public interface DateFromTheAct extends Rule<DateFromTheAct.Facts, Applying> {

  /**
   * The facts that the cases read.
   *
   * @param dates the dates of the act
   * @param whole from which day the whole act applies
   * @param canApplyFrom the days that a provision of the act can apply from
   * @param placeDays the days for the change at the place. They are empty for the act as a whole.
   */
  @ValueObject
  record Facts(
      List<ActDate> dates, WholeAct whole, Set<LocalDate> canApplyFrom, Set<LocalDate> placeDays) {

    public Facts {
      dates = List.copyOf(dates);
      canApplyFrom = Set.copyOf(canApplyFrom);
      placeDays = Set.copyOf(placeDays);
    }

    /** Returns the dates that have a day. */
    List<ActDate> dated() {
      return dates.stream().filter(date -> date.date() != null).toList();
    }

    /** Returns the dates that have a day and are not the entry into force. */
    List<ActDate> application() {
      return dated().stream().filter(date -> date.kind() != ActDate.Kind.ENTRY_INTO_FORCE).toList();
    }

    /** Returns the day from which the whole act applies, if the data tells it. */
    Optional<LocalDate> wholeDay() {
      return whole.from().map(ActDate::date);
    }

    /** Returns the one day at the place, if the place has one day. */
    Optional<LocalDate> placeDay() {
      return placeDays.size() == 1 ? Optional.of(placeDays.iterator().next()) : Optional.empty();
    }

    /** Returns the dates on {@code day}. */
    List<ActDate> on(LocalDate day) {
      return dated().stream().filter(date -> day.equals(date.date())).toList();
    }

    /** Returns the days of {@code some} dates, in order. */
    static List<LocalDate> days(List<ActDate> some) {
      return some.stream().map(ActDate::date).filter(Objects::nonNull).distinct().sorted().toList();
    }
  }

  /**
   * Cellar has no dates of the act. The change applies from the one day at its place, and the date
   * has no clause. For example, 1335/2008 in 881/2004.
   */
  @Order(10)
  final class NoDatesOfTheAct implements DateFromTheAct {
    @Override
    public boolean supports(Facts facts) {
      return facts.dates().isEmpty() && facts.placeDay().isPresent();
    }

    @Override
    public Applying answer(Facts facts) {
      return new Applying.From(facts.placeDay().orElseThrow(), false, List.of());
    }
  }

  /** Cellar has no day for the act's application. A clause of the act sets the day. */
  @Order(20)
  final class AClauseSetsTheDay implements DateFromTheAct {
    @Override
    public boolean supports(Facts facts) {
      var otherThanEntryIntoForce =
          facts.dates().stream().anyMatch(date -> date.kind() != ActDate.Kind.ENTRY_INTO_FORCE);
      return !facts.dates().isEmpty()
          && (facts.dated().isEmpty()
              || (facts.application().isEmpty() && otherThanEntryIntoForce));
    }

    @Override
    public Applying answer(Facts facts) {
      return new Applying.SetBy(
          facts.dates().stream().filter(date -> date.date() == null).toList());
    }
  }

  /**
   * The only date of the act is its entry into force. The act applies from that day. A directive is
   * only in force from it: the Member States apply it through their own measures, so the data does
   * not tell from when it applies.
   */
  @Order(30)
  final class OnlyItsEntryIntoForce implements DateFromTheAct {
    @Override
    public boolean supports(Facts facts) {
      return facts.application().isEmpty() && Facts.days(facts.dated()).size() == 1;
    }

    @Override
    public Applying answer(Facts facts) {
      var dated = facts.dated();
      return facts
          .wholeDay()
          .<Applying>map(day -> new Applying.From(day, true, dated))
          .orElseGet(() -> new Applying.InForce(Facts.days(dated).getFirst(), dated));
    }
  }

  /**
   * The place has one day for the change, and a provision of the act can apply from that day.
   * Cellar gives the day, or it is the date of the part that the act is named for. The change
   * applies from that day.
   */
  @Order(40)
  final class TheDayAtThePlace implements DateFromTheAct {
    @Override
    public boolean supports(Facts facts) {
      return !facts.dates().isEmpty()
          && facts.placeDay().filter(facts.canApplyFrom()::contains).isPresent();
    }

    @Override
    public Applying answer(Facts facts) {
      var day = facts.placeDay().orElseThrow();
      var on = facts.on(day);
      return new Applying.From(
          day, on.stream().allMatch(date -> date.kind() == ActDate.Kind.ENTRY_INTO_FORCE), on);
    }
  }

  /**
   * The act has one day of application, and that day is for the whole act. The change applies from
   * that day.
   */
  @Order(50)
  final class OneDayForTheWholeAct implements DateFromTheAct {
    @Override
    public boolean supports(Facts facts) {
      var application = facts.application();
      return Facts.days(application).size() == 1
          && application.stream().noneMatch(ActDate::forPart)
          && facts.wholeDay().isPresent();
    }

    @Override
    public Applying answer(Facts facts) {
      return new Applying.From(facts.wholeDay().orElseThrow(), false, facts.application());
    }
  }

  /**
   * No other case is true. The act applies from more than one day: one for each day of its dates.
   */
  @Order(60)
  final class MoreThanOneDay implements DateFromTheAct {
    @Override
    public boolean supports(Facts facts) {
      return !facts.dates().isEmpty();
    }

    @Override
    public Applying answer(Facts facts) {
      var dated = facts.dated();
      var wholeDay = facts.wholeDay();
      var parts =
          Facts.days(dated).stream()
              .map(day -> {
                var on = facts.on(day);
                return new Applying.Start(
                    day,
                    on.stream().allMatch(date -> date.kind() == ActDate.Kind.ENTRY_INTO_FORCE),
                    on.stream().allMatch(ActDate::forPart));
              })
              .toList();
      var first =
          parts.stream()
              .filter(part -> !part.entryIntoForce() || wholeDay.equals(Optional.of(part.day())))
              .findFirst()
              .orElseGet(parts::getFirst)
              .day();
      return new Applying.FromMoreThanOneDay(parts, first, dated);
    }
  }
}
