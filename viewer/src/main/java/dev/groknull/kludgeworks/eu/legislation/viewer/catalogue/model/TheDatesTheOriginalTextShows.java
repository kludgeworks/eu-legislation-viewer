// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The original text tells from which day the act applies, if the act does not apply in full from
 * the first day of the text. That day is the earliest date of the act on or after the first day,
 * and an entry into force is not such a date. The act applies in part from that day if each of its
 * other dates on that day is for a part. The text also tells the day from which the whole act
 * applies, if that day is later, also after the end of the text. For example, the original text of
 * 2018/1862 starts on 27 December 2018: the act applies in part from that day, and in full from 7
 * March 2023. A consolidation tells none of this.
 *
 * @param version the version
 * @param dates the own dates of the act
 * @param wholeAct the day from which the whole act applies, or null if the dates do not give it
 */
public record TheDatesTheOriginalTextShows(
    Version version, List<ActDate> dates, @Nullable LocalDate wholeAct)
    implements Rule<Optional<TheDatesTheOriginalTextShows.Shown>> {

  public TheDatesTheOriginalTextShows {
    dates = List.copyOf(dates);
  }

  /**
   * What the original text tells.
   *
   * @param from the day from which the act first applies
   * @param inPart whether it applies only in part from {@code from}
   * @param inFull the day from which the whole act applies, if that is after {@code from}, or null
   */
  @ValueObject
  public record Shown(LocalDate from, boolean inPart, @Nullable LocalDate inFull) {}

  @Override
  public Optional<Shown> answer() {
    var start = version.date();
    if (version.kind() != Version.Kind.ORIGINAL) {
      return Optional.empty();
    }
    var applying =
        dates.stream()
            .filter(date -> date.kind() != ActDate.Kind.ENTRY_INTO_FORCE && date.date() != null)
            .filter(date -> !Objects.requireNonNull(date.date()).isBefore(start))
            .toList();
    var whole = wholeAct;
    return applying.stream()
        .map(ActDate::date)
        .filter(Objects::nonNull)
        .min(Comparator.naturalOrder())
        .flatMap(from -> {
          var inPart =
              applying.stream().filter(date -> from.equals(date.date())).allMatch(ActDate::forPart);
          var inFull = whole != null && whole.isAfter(from) ? whole : null;
          return from.equals(start) && !inPart
              ? Optional.empty()
              : Optional.of(new Shown(from, inPart, inFull));
        });
  }
}
