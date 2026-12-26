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
 * compare a day with ({@link TheStateOnADay.Days}).
 */
public final class TheDaysOfAnAct {

  private TheDaysOfAnAct() {}

  /**
   * {@snippet
   *  lang="properties" file="catalogue/the-state-on-a-day.feature" region="only-an-act-on-its-own-ends"
   * }
   *
   * @param itself whether it is the act on its own, not one change
   * @param endOfValidity the end of validity of the act on its own, or null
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
     * @param inFull the date from which the whole act applies, or null
     * @param endOfValidity the end of validity, or null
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
   * {@snippet lang="properties" file="catalogue/the-state-on-a-day.feature" region="one-more-day"}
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
   * {@snippet
   *  lang="properties" file="catalogue/the-state-on-a-day.feature" region="the-earliest-entry-into-force"
   * }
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
   * The first and the last day from which an act, or a change of it, can apply.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-state-on-a-day.feature" region="the-first-and-the-last-day"
   * }
   *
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
        case Applying.From from -> new Days(from.day(), from.day(), null);
        case Applying.FromMoreThanOneDay more ->
            new Days(more.first(), oneMoreDay ? null : more.starts().getLast().day(), null);
        case null, default -> new Days(null, null, null);
      };
    }
  }

  /**
   * The answer is the date of provisional application, or none.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-state-on-a-day.feature" region="the-day-of-provisional-application"
   * }
   *
   * @param applying when the act, or the change, applies, or null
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
   * The answer is the first day from which the act applies provisionally, or none.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-state-on-a-day.feature" region="provisional-in-part"}
   *
   * @param applying when the change applies, or null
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
