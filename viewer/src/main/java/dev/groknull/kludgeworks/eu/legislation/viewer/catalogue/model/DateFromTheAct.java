// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies.WholeAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * From when does a change of an act apply. The date of a change comes from the dates of the act
 * that made it, not from the date of the text that first has the change. The first case that is
 * true for the act gives the date. No case is true if Cellar has no dates of the act and the place
 * does not have one day: the answer is then empty.
 *
 * @param dates the dates of the act
 * @param whole from which day the whole act applies
 * @param canApplyFrom the days that a provision of the act can apply from
 * @param placeDays the days for the change at the place. They are empty for the act as a whole.
 */
public record DateFromTheAct(
    List<ActDate> dates, WholeAct whole, Set<LocalDate> canApplyFrom, Set<LocalDate> placeDays)
    implements Rule<Optional<Applying>> {

  public DateFromTheAct {
    dates = List.copyOf(dates);
    canApplyFrom = Set.copyOf(canApplyFrom);
    placeDays = Set.copyOf(placeDays);
  }

  @Override
  public Optional<Applying> answer() {
    var placeDay = placeDay();
    var dated = dated();
    var application = application();
    var wholeDay = wholeDay();
    // Cellar has no dates of the act. The change applies from the one day at its place, and the
    // date has no clause. For example, 1335/2008 in 881/2004.
    if (dates.isEmpty() && placeDay.isPresent()) {
      return Optional.of(new Applying.From(placeDay.orElseThrow(), false, List.of()));
    }
    // Cellar has no day for the act's application. A clause of the act sets the day.
    var otherThanEntryIntoForce =
        dates.stream().anyMatch(date -> date.kind() != ActDate.Kind.ENTRY_INTO_FORCE);
    if (!dates.isEmpty()
        && (dated.isEmpty() || (application.isEmpty() && otherThanEntryIntoForce))) {
      return Optional.of(
          new Applying.SetBy(dates.stream().filter(date -> date.date() == null).toList()));
    }
    // The only date of the act is its entry into force. The act applies from that day. A directive
    // is only in force from it: the Member States apply it through their own measures, so the data
    // does not tell from when it applies.
    if (application.isEmpty() && days(dated).size() == 1) {
      return Optional.of(
          wholeDay
              .<Applying>map(day -> new Applying.From(day, true, dated))
              .orElseGet(() -> new Applying.InForce(days(dated).getFirst(), dated)));
    }
    // The place has one day for the change, and a provision of the act can apply from that day.
    // Cellar gives the day, or it is the date of the part that the act is named for. The change
    // applies from that day.
    if (!dates.isEmpty() && placeDay.filter(canApplyFrom::contains).isPresent()) {
      var day = placeDay.orElseThrow();
      var on = on(day);
      return Optional.of(
          new Applying.From(
              day, on.stream().allMatch(date -> date.kind() == ActDate.Kind.ENTRY_INTO_FORCE), on));
    }
    // The act has one day of application, and that day is for the whole act. The change applies
    // from that day.
    if (days(application).size() == 1
        && application.stream().noneMatch(ActDate::forPart)
        && wholeDay.isPresent()) {
      return Optional.of(new Applying.From(wholeDay.orElseThrow(), false, application));
    }
    // No other case is true. The act applies from more than one day: one for each day of its
    // dates.
    if (!dates.isEmpty()) {
      return Optional.of(moreThanOneDay(dated, wholeDay.orElse(null)));
    }
    return Optional.empty();
  }

  /** Returns the start of each day of the dates, and the first of them. */
  private Applying moreThanOneDay(List<ActDate> dated, @Nullable LocalDate wholeDay) {
    var parts =
        days(dated).stream()
            .map(day -> {
              var on = on(day);
              return new Applying.Start(
                  day,
                  on.stream().allMatch(date -> date.kind() == ActDate.Kind.ENTRY_INTO_FORCE),
                  on.stream().allMatch(ActDate::forPart));
            })
            .toList();
    var first =
        parts.stream()
            .filter(part -> !part.entryIntoForce() || part.day().equals(wholeDay))
            .findFirst()
            .orElseGet(parts::getFirst)
            .day();
    return new Applying.FromMoreThanOneDay(parts, first, dated);
  }

  /** Returns the dates that have a day. */
  private List<ActDate> dated() {
    return dates.stream().filter(date -> date.date() != null).toList();
  }

  /** Returns the dates that have a day and are not the entry into force. */
  private List<ActDate> application() {
    return dated().stream().filter(date -> date.kind() != ActDate.Kind.ENTRY_INTO_FORCE).toList();
  }

  /** Returns the day from which the whole act applies, if the data tells it. */
  private Optional<LocalDate> wholeDay() {
    return whole.from().map(ActDate::date);
  }

  /** Returns the one day at the place, if the place has one day. */
  private Optional<LocalDate> placeDay() {
    return placeDays.size() == 1 ? Optional.of(placeDays.iterator().next()) : Optional.empty();
  }

  /** Returns the dates on {@code day}. */
  private List<ActDate> on(LocalDate day) {
    return dated().stream().filter(date -> day.equals(date.date())).toList();
  }

  /** Returns the days of {@code some} dates, in order. */
  private static List<LocalDate> days(List<ActDate> some) {
    return some.stream().map(ActDate::date).filter(Objects::nonNull).distinct().sorted().toList();
  }
}
