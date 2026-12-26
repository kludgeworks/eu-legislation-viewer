// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ChangeOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LegalState;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Periods;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Stands;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.State;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.WhenChangesApply;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheDaysOfAnAct.OneMoreDay;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheDaysOfAnAct.OnlyAnActOnItsOwnEnds;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheDaysOfAnAct.ProvisionalInPart;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheDaysOfAnAct.TheDayOfProvisionalApplication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheDaysOfAnAct.TheEarliestEntryIntoForce;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheDaysOfAnAct.TheFirstAndTheLastDay;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheStateOnADay.AnActWithNoChangedPlaceIsOneChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Asks the rule points about the dates of one act: from when it applies, and its state on each day.
 * It finds the facts that the rules read and gives them to the points. It decides nothing about the
 * law.
 */
@Service
public class DatesOfAnAct {

  private final Citations citations;

  DatesOfAnAct(Citations citations) {
    this.citations = citations;
  }

  /** Returns what the dates of {@code id} tell. {@code of} has the dates: it is the act itself. */
  public DatedAct of(Act of, ActIdentifier id) {
    return of(of.dates(), id);
  }

  /**
   * Returns what the dates of {@code id} tell. {@code all} are the dates that an act has. It asks
   * the rules in order: the dates for the whole act, from which day the whole act applies, and the
   * days that a provision can apply from.
   */
  public DatedAct of(ActDates all, ActIdentifier id) {
    var dates = all.datesOf(id);
    var forTheWholeAct = new DateForAPart(dates).answer();
    var appliesFrom = new WholeActAppliesFrom(forTheWholeAct, id.directive()).answer();
    var days = new ADayTheActCanApplyFrom(dates, appliesFrom).answer();
    return new DatedAct(id, dates, forTheWholeAct, appliesFrom, days);
  }

  /**
   * Returns when the act applies at a place for which Cellar gives {@code placeDays}. They are
   * empty for the act as a whole. The answer is empty if Cellar has no dates of the act, and the
   * place does not have one day.
   */
  public Optional<Applying> applying(DatedAct act, Set<LocalDate> placeDays) {
    return new DateFromTheAct(act.dates(), act.appliesFrom(), act.canApplyFrom(), placeDays)
        .answer();
  }

  /**
   * Returns when each change of {@code changes} applies ({@link #applying(DatedAct, Set)}). {@code
   * all} are the dates that the amended act has.
   */
  public WhenChangesApply applying(ActDates all, Set<ChangeOfAnAct> changes) {
    var dated = new HashMap<ActIdentifier, DatedAct>();
    var answers = new HashMap<ChangeOfAnAct, Applying>();
    for (var change : changes) {
      applying(dated.computeIfAbsent(change.amending(), id -> of(all, id)), change.placeDays())
          .ifPresent(answer -> answers.put(change, answer));
    }
    return new WhenChangesApply(changes, answers);
  }

  /**
   * Returns the day from which a change of {@code amending} applies, if the data gives one day for
   * it: {@link #applying} gives a day, and not parts. {@code all} are the dates that the amended
   * act has, and {@code placeDays} are the days that Cellar gives for the place of the change.
   * Returns empty if the data does not tell the part of the change.
   */
  public Optional<LocalDate> changeAppliesFrom(
      ActDates all, ActIdentifier amending, Set<LocalDate> placeDays) {
    return applying(of(all, amending), placeDays)
        .flatMap(applying ->
            switch (applying) {
              case Applying.From from -> Optional.of(from.day());
              case Applying.FromMoreThanOneDay _, Applying.SetBy _, Applying.InForce _ ->
                  Optional.empty();
            });
  }

  /**
   * Returns the states of the act as its dates tell them, or of one change that it makes at a place
   * for which Cellar gives {@code placeDays}.
   */
  public Periods<LegalState> state(DatedAct act, Set<LocalDate> placeDays) {
    return states(act, applying(act, placeDays).orElse(null), null);
  }

  /**
   * Returns the states of the act itself. It can apply in part, and after its end of validity it is
   * no longer in force.
   */
  public Periods<LegalState> state(DatedAct act, Act itself) {
    return states(act, applying(act, Set.of()).orElse(null), itself);
  }

  /**
   * Returns the provisional application of the act itself on {@code day}: the act applies
   * provisionally, before it enters into force. Empty if it does not apply provisionally on that
   * day.
   */
  public Optional<LegalState.AppliesProvisionally> provisionallyOn(
      DatedAct act, Act itself, LocalDate day) {
    return state(act, itself).on(day) instanceof LegalState.AppliesProvisionally applies
        ? Optional.of(applies)
        : Optional.empty();
  }

  /**
   * Returns the provisional application of the act itself on {@code day}: the act applies
   * provisionally, before it enters into force. Empty if it does not apply provisionally on that
   * day.
   */
  public Optional<LegalState.AppliesProvisionally> provisionallyOn(Act itself, LocalDate day) {
    return provisionallyOn(of(itself, itself.id()), itself, day);
  }

  /** Returns whether {@code act} was adopted on or before {@code day}. */
  public boolean adoptedBy(Act act, LocalDate day) {
    return !day.isBefore(Objects.requireNonNull(act.dateOfDocument()));
  }

  /**
   * Returns what {@code version} of {@code act} tells of the days from which the act applies
   * ({@link TheDatesTheOriginalTextShows}). Empty if it tells nothing.
   */
  public Optional<TheDatesTheOriginalTextShows.Shown> originalTextShows(Act act, Version version) {
    return new TheDatesTheOriginalTextShows(
            version,
            act.dates().own(),
            of(act, act.id()).appliesFrom().from().map(ActDate::date).orElse(null))
        .answer();
  }

  /**
   * Returns {@code amending}, an act that amends {@code act}, for each day: when it applies, its
   * changes to the text in {@code language}, and how it stands. It asks the state of each change,
   * and which states count ({@link AnActWithNoChangedPlaceIsOneChange}). On the day before the
   * first start, and on each day that a state starts, it counts the states of the changes and asks
   * the rule {@link TheStateOfAnAmendingAct}.
   *
   * @param changes the changes of {@code amending} to the text in {@code language}
   */
  public ActOverTime.Amending amending(
      Act act, ActIdentifier amending, Language language, List<Amendment> changes) {
    var dated = of(act, amending);
    var timelines =
        new AnActWithNoChangedPlaceIsOneChange(
                state(dated, Set.of()),
                changes.stream().map(change -> state(dated, ActDates.days(change))).toList())
            .answer();
    var starts = new TreeSet<LocalDate>();
    timelines.forEach(each -> starts.addAll(each.starts()));
    var first = starts.isEmpty() ? LocalDate.EPOCH : starts.first().minusDays(1);
    var standing = Periods.always(stands(timelines, first));
    starts.forEach(start -> standing.from(start, stands(timelines, start)));
    return new ActOverTime.Amending(
        amending,
        citations.reference(act, amending, language),
        standing.build(),
        applying(dated, Set.of()).orElse(null),
        changes);
  }

  /** Counts the states of the changes on {@code day}, and asks how the amending act stands. */
  private Stands stands(List<Periods<LegalState>> timelines, LocalDate day) {
    var ofChanges = timelines.stream().map(each -> each.on(day).state()).toList();
    var applies = count(ofChanges, State.APPLIES) + count(ofChanges, State.APPLIES_PROVISIONALLY);
    var notApplying = count(ofChanges, State.NOT_APPLYING);
    var notKnown = count(ofChanges, State.NOT_KNOWN);
    return new Stands(
        new TheStateOfAnAmendingAct(ofChanges, applies, notApplying, notKnown).answer(),
        applies,
        notApplying,
        notKnown);
  }

  private static int count(List<State> states, State state) {
    return (int) states.stream().filter(each -> each == state).count();
  }

  /**
   * Returns whether a clause of the act sets one more day that Cellar does not give ({@link
   * OneMoreDay}).
   */
  public boolean oneMoreDay(DatedAct act) {
    return new OneMoreDay(act.dates()).answer();
  }

  /**
   * Asks the rules of the days of the act in sequence, and gives each answer to the next rule. Then
   * it asks each rule of the state on a day that gives a period, and puts the periods in sequence.
   *
   * @param itself the act on its own, or null for one change
   * @throws IllegalStateException if the rules do not give one state for each day
   */
  private Periods<LegalState> states(
      DatedAct act, @Nullable Applying applying, @Nullable Act itself) {
    var own =
        new OnlyAnActOnItsOwnEnds(
                itself != null,
                act.appliesFrom(),
                itself == null ? null : itself.endOfValidity(),
                itself == null ? List.of() : itself.repealedBy())
            .answer();
    var more = oneMoreDay(act);
    var entry = new TheEarliestEntryIntoForce(act.dates()).answer().orElse(null);
    var can = new TheFirstAndTheLastDay(act.dates(), applying, own.inFull(), more).answer();
    var provisionalFrom =
        new TheDayOfProvisionalApplication(
                act.dates(), act.forTheWholeAct(), applying, own.itself())
            .answer()
            .orElse(null);
    var inPart = new ProvisionalInPart(act.dates(), applying, own.itself()).answer().orElse(null);
    var days =
        new TheStateOnADay.Days(
            entry,
            own.endOfValidity(),
            can.first(),
            can.last(),
            can.part(),
            provisionalFrom == null ? null : provisionalFrom.date(),
            inPart);
    var facts = new StateFacts(days, applying, own.inFull(), provisionalFrom, own.repealedBy());
    var periods = new TheStateOnADay(facts).answer();
    for (int i = 0; i < periods.size(); i++) {
      var from = i == 0 ? null : periods.get(i - 1).until();
      var end = i == periods.size() - 1 && periods.get(i).until() != null;
      if (!Objects.equals(periods.get(i).from(), from) || (i > 0 && from == null) || end) {
        throw new IllegalStateException(
            "The rules do not give one state for each day of " + act.id() + ": " + periods);
      }
    }
    return new Periods<>(periods);
  }
}
