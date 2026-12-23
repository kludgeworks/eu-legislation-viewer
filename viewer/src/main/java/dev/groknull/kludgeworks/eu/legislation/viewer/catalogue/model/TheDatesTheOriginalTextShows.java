// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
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
 */
@Kludgement(group = RuleGroup.THE_VERSIONS_OF_AN_ACT, name = "the-dates-the-original-text-shows")
public final class TheDatesTheOriginalTextShows
    implements Rule<
        TheDatesTheOriginalTextShows.Facts, Optional<TheDatesTheOriginalTextShows.Shown>> {

  /**
   * The facts that the rule reads.
   *
   * @param version the version
   * @param dates the own dates of the act
   * @param wholeAct the day from which the whole act applies, or null if the dates do not give it
   */
  @ValueObject
  record Facts(Version version, List<ActDate> dates, @Nullable LocalDate wholeAct) {
    Facts {
      dates = List.copyOf(dates);
    }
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
  public Optional<Shown> answer(TheDatesTheOriginalTextShows.Facts facts) {
    var start = facts.version().date();
    if (facts.version().kind() != Version.Kind.ORIGINAL) {
      return Optional.empty();
    }
    var applying =
        facts.dates().stream()
            .filter(date -> date.kind() != ActDate.Kind.ENTRY_INTO_FORCE && date.date() != null)
            .filter(date -> !Objects.requireNonNull(date.date()).isBefore(start))
            .toList();
    return applying.stream()
        .map(ActDate::date)
        .filter(Objects::nonNull)
        .min(Comparator.naturalOrder())
        .flatMap(from -> {
          var inPart =
              applying.stream().filter(date -> from.equals(date.date())).allMatch(ActDate::forPart);
          var wholeAct = facts.wholeAct();
          var inFull = wholeAct != null && wholeAct.isAfter(from) ? wholeAct : null;
          return from.equals(start) && !inPart
              ? Optional.empty()
              : Optional.of(new Shown(from, inPart, inFull));
        });
  }
}
