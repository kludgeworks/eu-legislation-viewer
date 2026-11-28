// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A day from which an act applies, as a page says it: the day, the source that gave it where the
 * source is not Cellar, and the clause that sets it. For example:
 *
 * <ul>
 *   <li>"1 June 2017"
 *   <li>"2 July 2020 (from the Official Journal)"
 *   <li>"1 August 2022 (from the enacted text) · Article 2 of 2022/1190"
 * </ul>
 */
final class Dated {

  private Dated() {}

  /** Returns {@code day} with the note of {@code source}. */
  static Message day(LocalDate day, ActDate.Source source) {
    return Message.of("date.sourced").with("day", day).with("source", source);
  }

  /**
   * Returns {@code day} with the note of its source. {@code dates} are dates of one act. The source
   * is the least certain source of the dates that have the day.
   */
  static Message day(LocalDate day, List<ActDate> dates) {
    return day(day, ActDate.Source.on(dates, day).orElse(ActDate.Source.CELLAR));
  }

  /**
   * Returns {@code day} with the note of its source and with {@code clause}, the provisions that
   * set it. {@code clause} is null if the data names no provision.
   */
  static Message day(LocalDate day, List<ActDate> dates, @Nullable Message clause) {
    var sourced = day(day, dates);
    return clause == null
        ? sourced
        : Message.of("date.clause").with("day", sourced).with("clause", clause);
  }
}
