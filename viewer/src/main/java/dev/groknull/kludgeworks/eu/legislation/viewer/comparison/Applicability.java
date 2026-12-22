// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * From when a change that an act made to a difference applies, as the sidenote of the difference
 * dates it. ELI calls this the date of applicability. The date comes from the dates of the act that
 * made the change, never from the date of a version.
 */
@ValueObject
public sealed interface Applicability {

  /** Returns the act that made the change. */
  ActIdentifier act();

  /**
   * An amending act's change applies as the act's dates tell ({@link DatesOfAnAct#applying}).
   *
   * @param act the amending act
   * @param applying when it applies: from one day, from more than one day, from a day that a clause
   *     sets, or in force from a day
   * @param clause the provisions of the act that set its dates. Empty where Cellar does not say.
   * @param amendedBy the later acts that amended those provisions: they amended the date
   * @param setBy the later acts that set the day that those provisions left to them
   */
  record Applies(
      ActIdentifier act,
      Applying applying,
      List<ActDate.Provision> clause,
      List<ActIdentifier> amendedBy,
      List<ActIdentifier> setBy)
      implements Applicability {
    public Applies {
      clause = List.copyOf(clause);
      amendedBy = List.copyOf(amendedBy);
      setBy = List.copyOf(setBy);
    }
  }

  /**
   * A corrigendum corrects its act from the start.
   *
   * @param act the corrigendum
   * @param corrected the act that it corrects
   * @param from the earliest day from which the corrected act applies, else its entry into force.
   *     Null where the act has no dated day.
   * @param firstIn the day of the first text between the two days of the comparison that has the
   *     corrigendum. Null where none has it.
   */
  record Corrects(
      ActIdentifier act,
      ActIdentifier corrected,
      @Nullable LocalDate from,
      @Nullable LocalDate firstIn)
      implements Applicability {}

  /**
   * Returns when the change that {@code each} made to a difference applies, in the comparison of
   * {@code from} with {@code to}. A corrigendum corrects from the start. For an amending act, the
   * days that may choose its date are those of {@link #daysBetween} if a part of it applies in the
   * step ({@code part}), else those of {@link WhenAChangeApplies#aStaleDayOfCellar}. Returns empty
   * where nothing can be said.
   *
   * @param amendments Cellar's amendments of the occurrence of the difference
   */
  static Optional<Applicability> of(
      Act act,
      Inclusions included,
      Version from,
      Version to,
      ActIdentifier each,
      List<Amendment> amendments,
      boolean part,
      DatesOfAnAct dates) {
    if (each.corrigendum()) {
      return Optional.of(corrects(act, included, from, to, each));
    }
    return of(
        act,
        each,
        part
            ? daysBetween(act, each, from, to)
            : WhenAChangeApplies.aStaleDayOfCellar(amendments, each, from),
        dates);
  }

  /**
   * Returns when {@code amending} applies, as its dates in {@code act} tell ({@link
   * DatesOfAnAct#applying}), with the clause that sets the date ({@link
   * WhenAChangeApplies#theClauseOfTheDate}). {@code days} are the days that Cellar gives for the
   * place. Returns empty where Cellar has no dates of the act and no one day for the place, or
   * where nothing can be said.
   */
  static Optional<Applicability> of(
      Act act, ActIdentifier amending, Set<LocalDate> days, DatesOfAnAct dates) {
    return dates
        .applying(dates.of(act, amending), days)
        .flatMap(applying -> WhenAChangeApplies.theClauseOfTheDate(amending, applying));
  }

  /** Returns the days of {@code amending}'s dates after {@code from}, up to {@code to}. */
  static Set<LocalDate> daysBetween(Act act, ActIdentifier amending, Version from, Version to) {
    return act.dates().datesOf(amending).stream()
        .map(ActDate::date)
        .filter(Objects::nonNull)
        .filter(day -> day.isAfter(from.date()) && !day.isAfter(to.date()))
        .collect(Collectors.toSet());
  }

  /**
   * Returns how {@code corrigendum} corrects its act ({@link
   * WhenAChangeApplies#corrigendumCorrectsFromTheStart}), with the first text after {@code from},
   * up to {@code to}, that has it.
   */
  static Corrects corrects(
      Act act, Inclusions included, Version from, Version to, ActIdentifier corrigendum) {
    var corrected = corrigendum.corrected().orElseThrow();
    return WhenAChangeApplies.corrigendumCorrectsFromTheStart(
        corrigendum,
        corrected,
        act.dates().datesOf(corrected),
        firstIncluding(included, from, to, corrigendum).map(Version::date).orElse(null));
  }

  /**
   * Returns the first version after {@code from}, up to {@code to}, that includes {@code amending}.
   */
  static Optional<Version> firstIncluding(
      Inclusions included, Version from, Version to, ActIdentifier amending) {
    return included.timeline().versions().stream()
        .filter(v -> v.date().isAfter(from.date()) && !v.date().isAfter(to.date()))
        .filter(v -> included.includes(v, amending))
        .findFirst();
  }
}
