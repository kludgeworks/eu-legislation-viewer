// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * The day control of a page: the field that sets the day of the page, or its two days. The
 * composable in {@code catalogue/web/Day.kt} writes a form with date boxes. The element {@code
 * <day-picker>} makes one field and a calendar of it.
 *
 * <p>The calendar marks the days on which an amending act changes the act, {@link
 * ActOverTime#daysOfChange}. This view says, for each such day, what each act does on it:
 *
 * <ul>
 *   <li>"2021/255 applies from this day"
 *   <li>"A part of 2022/1190 applies from this day"
 *   <li>"2019/878 is in force from this day", where Cellar does not tell from when the act applies
 * </ul>
 *
 * @param on the day of the page, as a date box has it. For a page with two days, it is the second
 *     day.
 * @param from the first day of a page with two days. Null for a page with one day.
 * @param single the address that takes one day, in the parameter {@code on}
 * @param range the address that takes two days, in the parameters {@code from} and {@code to}. Null
 *     if the page takes one day only.
 * @param occurrence the eId of the provision that a page with two days is limited to, which the
 *     form keeps. Null for the whole act.
 * @param changes the days with a change, for the calendar, in order. Each day has what each act
 *     does on it, one message for each act.
 */
public record DayView(
    String on,
    @Nullable String from,
    String single,
    @Nullable String range,
    @Nullable String occurrence,
    SortedMap<LocalDate, List<Message>> changes) {

  public DayView {
    changes = Collections.unmodifiableSortedMap(new TreeMap<>(changes));
  }

  /**
   * Returns the days with a change as the calendar reads them, in {@code words}. The days are in
   * order, with a semicolon between them. A day is its ISO date, an equals sign, and what each act
   * does on it, with a vertical bar between the acts.
   */
  public String changes(Words words) {
    return changes.entrySet().stream()
        .map(each ->
            each.getKey()
                + "="
                + each.getValue().stream().map(words::text).collect(Collectors.joining("|")))
        .collect(Collectors.joining(";"));
  }

  private static SortedMap<LocalDate, List<Message>> changes(
      ActOverTime overTime, Function<ActIdentifier, String> cite) {
    var changes = new TreeMap<LocalDate, List<Message>>();
    overTime
        .daysOfChange()
        .forEach((day, acts) ->
            changes.put(
                day,
                acts.stream()
                    .map(amending -> does(overTime, amending, cite.apply(amending)))
                    .toList()));
    return changes;
  }

  /**
   * Returns the day control of a page of the act of {@code overTime}.
   *
   * @param day the day of the page, or its second day
   * @param first the first day of a page with two days, or null
   * @param cite how the page cites an act that the act names
   */
  static DayView of(
      ActOverTime overTime,
      LocalDate day,
      @Nullable LocalDate first,
      String single,
      @Nullable String range,
      @Nullable String occurrence,
      Function<ActIdentifier, String> cite) {
    return new DayView(
        day.toString(),
        first == null ? null : first.toString(),
        single,
        range,
        occurrence,
        changes(overTime, cite));
  }

  /** Returns what {@code amending} does on one of its days of change. */
  private static Message does(ActOverTime overTime, ActIdentifier amending, String cited) {
    var key =
        overTime
            .applying(amending)
            .map(applying ->
                switch (applying) {
                  case Applying.FromMoreThanOneDay _ -> "day.change.part";
                  case Applying.InForce _ -> "day.change.inForce";
                  case Applying.From _, Applying.SetBy _ -> "day.change.applies";
                })
            .orElse("day.change.act");
    return Message.of(key).with("act", cited);
  }
}
