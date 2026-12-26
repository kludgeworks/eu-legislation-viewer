// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LegalState;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Periods;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Periods.Period;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The metarule of the feature "The state on a day". Each state has one rule, a record that gives
 * the days of that state, or none. The answer is the periods of the states that the rules give, by
 * their first day. On a day, one rule is true and the others are not: {@link DatesOfAnAct} checks
 * it. A {@link LegalState} has the state and the facts that give it: a page puts them into words,
 * and does not look them up again.
 */
public record TheStateOnADay(StateFacts facts) implements Rule<List<Period<LegalState>>> {

  @Override
  public List<Period<LegalState>> answer() {
    return Stream.of(
            new NotYetInForce(facts).answer(),
            new AppliesProvisionallyRule(facts).answer(),
            new NoLongerInForceRule(facts).answer(),
            new AppliesRule(facts).answer(),
            new DoesNotApplyYet(facts).answer(),
            new AppliesInPart(facts).answer(),
            new NotKnownRule(facts).answer())
        .flatMap(Optional::stream)
        .sorted(
            Comparator.comparing(Period::from, Comparator.nullsFirst(Comparator.naturalOrder())))
        .toList();
  }

  /**
   * The days that the rules compare a day with, for an act on its own or for one change.
   *
   * @param entryIntoForce the entry into force of the act, or null if Cellar does not give it
   * @param endOfValidity the end of validity of the act. Null if it has none, or for a change.
   * @param first the first day from which it can apply, or null if the data gives no such day
   * @param last the last day from which it can apply. It is {@code first} if it can apply from one
   *     day. Null if the data gives no day, or if a clause sets one more day that Cellar does not
   *     give.
   * @param part for an act on its own whose whole-act day the data tells: its first date for a part
   *     before that day. Else null.
   * @param provisional the day from which it applies provisionally, before the act enters into
   *     force, or null if it has none. For an act on its own, the first such day of the whole act.
   *     For a change, the day that Cellar gives for it, if the act applies provisionally from that
   *     day.
   * @param provisionalInPart for a change of an act that applies provisionally, if the data does
   *     not tell if the change applies provisionally: the first day from which the act applies
   *     provisionally. Else null.
   */
  @ValueObject
  public record Days(
      @Nullable LocalDate entryIntoForce,
      @Nullable LocalDate endOfValidity,
      @Nullable LocalDate first,
      @Nullable LocalDate last,
      @Nullable LocalDate part,
      @Nullable LocalDate provisional,
      @Nullable LocalDate provisionalInPart) {

    /**
     * Returns the days on which the act is in force: not before its entry into force, and not after
     * its end of validity. Empty if the act applies provisionally and Cellar does not give its
     * entry into force: the data gives no day on which it is in force.
     */
    public Optional<Span> inForce() {
      return (provisional != null || provisionalInPart != null) && entryIntoForce == null
          ? Optional.empty()
          : Optional.of(new Span(entryIntoForce, until()));
    }

    /** Returns the first day after the end of validity, or null if the act has none. */
    @Nullable LocalDate until() {
      return endOfValidity == null ? null : endOfValidity.plusDays(1);
    }
  }

  /**
   * Days in sequence, on which a state is true.
   *
   * @param from the first day, or null if each earlier day is in it
   * @param until the first day after it, or null if each later day is in it
   */
  @ValueObject
  public record Span(@Nullable LocalDate from, @Nullable LocalDate until) {

    /** Returns the period of these days, in which {@code state} is true. */
    Period<LegalState> period(LegalState state) {
      return new Period<>(from, until, state);
    }

    /** Returns the days from {@code from} to the day before {@code until}, or empty if none. */
    static Optional<Span> of(@Nullable LocalDate from, @Nullable LocalDate until) {
      return from != null && until != null && !from.isBefore(until)
          ? Optional.empty()
          : Optional.of(new Span(from, until));
    }

    /** Returns the later of two first days. Null is before each day. */
    static @Nullable LocalDate later(@Nullable LocalDate one, @Nullable LocalDate other) {
      if (one == null) {
        return other;
      }
      return other == null || one.isAfter(other) ? one : other;
    }

    /** Returns the earlier of two days. Null is after each day. */
    static @Nullable LocalDate earlier(@Nullable LocalDate one, @Nullable LocalDate other) {
      if (one == null) {
        return other;
      }
      return other == null || one.isBefore(other) ? one : other;
    }
  }

  /**
   * If the act applies provisionally before its entry into force, the period in which it is not yet
   * in force ends on the day of the provisional application. For a change, the period ends on the
   * day from which the change applies provisionally, or, if the data does not tell that day, on the
   * first day from which the act applies provisionally. The period is empty if Cellar gives neither
   * the entry into force nor a day of provisional application.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-state-on-a-day.feature" region="not-yet-in-force"}
   */
  record NotYetInForce(StateFacts facts) implements Rule<Optional<Period<LegalState>>> {
    private Optional<Span> span() {
      var days = facts.days();
      var start =
          Span.earlier(
              Span.earlier(days.entryIntoForce(), days.provisional()), days.provisionalInPart());
      return start == null ? Optional.empty() : Span.of(null, Span.earlier(start, days.until()));
    }

    @Override
    public Optional<Period<LegalState>> answer() {
      var days = facts.days();
      return span()
          .map(span ->
              span.period(new LegalState.NotInForce(days.entryIntoForce(), days.provisional())));
    }
  }

  /**
   * The period is empty if the act does not apply provisionally before its entry into force.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-state-on-a-day.feature" region="applies-provisionally"}
   */
  record AppliesProvisionallyRule(StateFacts facts) implements Rule<Optional<Period<LegalState>>> {
    private Optional<Span> span() {
      var days = facts.days();
      return days.provisional() == null
          ? Optional.empty()
          : Span.of(days.provisional(), Span.earlier(days.entryIntoForce(), days.until()));
    }

    @Override
    public Optional<Period<LegalState>> answer() {
      return span()
          .map(span ->
              span.period(
                  new LegalState.AppliesProvisionally(
                      Objects.requireNonNull(facts.provisional()), facts.days().entryIntoForce())));
    }
  }

  /**
   * The period is empty if the act has no end of validity.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-state-on-a-day.feature" region="no-longer-in-force"}
   */
  record NoLongerInForceRule(StateFacts facts) implements Rule<Optional<Period<LegalState>>> {
    private Optional<Span> span() {
      var days = facts.days();
      return days.endOfValidity() == null
          ? Optional.empty()
          : Optional.of(new Span(days.until(), null));
    }

    @Override
    public Optional<Period<LegalState>> answer() {
      return span()
          .map(span ->
              span.period(
                  new LegalState.NoLongerInForce(
                      Objects.requireNonNull(facts.days().endOfValidity()), facts.repealedBy())));
    }
  }

  /**
   * If a clause sets one more day that Cellar does not give, there is no last day. The period is
   * empty if there is no last day.
   *
   * {@snippet lang="properties" file="catalogue/the-state-on-a-day.feature" region="applies"}
   */
  record AppliesRule(StateFacts facts) implements Rule<Optional<Period<LegalState>>> {
    private Optional<Span> span() {
      var days = facts.days();
      return days.inForce()
          .filter(_ -> days.last() != null)
          .flatMap(inForce -> Span.of(Span.later(days.last(), inForce.from()), inForce.until()));
    }

    @Override
    public Optional<Period<LegalState>> answer() {
      return span()
          .map(span ->
              span.period(new LegalState.Applies(Objects.requireNonNull(facts.applying()))));
    }
  }

  /**
   * The period is empty if the data gives no day from which it can apply.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-state-on-a-day.feature" region="does-not-apply-yet"}
   */
  record DoesNotApplyYet(StateFacts facts) implements Rule<Optional<Period<LegalState>>> {
    private Optional<Span> span() {
      var days = facts.days();
      return days.inForce()
          .filter(_ -> days.first() != null)
          .flatMap(inForce ->
              Span.of(
                  inForce.from(),
                  Span.earlier(Span.earlier(days.first(), days.part()), inForce.until())));
    }

    @Override
    public Optional<Period<LegalState>> answer() {
      return span()
          .map(span ->
              span.period(new LegalState.NotApplying(Objects.requireNonNull(facts.applying()))));
    }
  }

  /**
   * If the data does not tell the day for the whole act, a date for a part does not give this
   * state. The period is empty if no part applies before the whole act.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-state-on-a-day.feature" region="applies-in-part"}
   */
  record AppliesInPart(StateFacts facts) implements Rule<Optional<Period<LegalState>>> {
    private Optional<Span> span() {
      var days = facts.days();
      return days.inForce()
          .filter(_ -> days.part() != null && days.last() != null)
          .flatMap(inForce ->
              Span.of(
                  Span.later(days.part(), inForce.from()),
                  Span.earlier(days.last(), inForce.until())));
    }

    @Override
    public Optional<Period<LegalState>> answer() {
      return span()
          .map(span ->
              span.period(
                  new LegalState.InPart(
                      Objects.requireNonNull(facts.applying()),
                      Objects.requireNonNull(facts.inFull()))));
    }
  }

  /**
   * For example, the state of the change of 22005A0210(01) at Part A of Annex VII to 22002A1230(01)
   * is not known from 1 May 2004 to 31 October 2005: the data does not tell if the change applies
   * provisionally. The period is empty if the data tells the state on each day.
   *
   * {@snippet lang="properties" file="catalogue/the-state-on-a-day.feature" region="not-known"}
   */
  record NotKnownRule(StateFacts facts) implements Rule<Optional<Period<LegalState>>> {
    private Optional<Span> span() {
      var days = facts.days();
      var inForce =
          days.inForce()
              .flatMap(span ->
                  days.first() == null
                      ? Span.of(span.from(), span.until())
                      : Span.of(
                          Span.later(days.first(), span.from()),
                          Span.earlier(days.last(), span.until())));
      if (days.provisionalInPart() == null) {
        return inForce;
      }
      var end =
          inForce.isPresent()
              ? inForce.orElseThrow().until()
              : Span.earlier(days.entryIntoForce(), days.until());
      return Span.of(days.provisionalInPart(), end);
    }

    @Override
    public Optional<Period<LegalState>> answer() {
      return span().map(span -> span.period(new LegalState.NotKnown(why(), facts.applying())));
    }

    private LegalState.Why why() {
      if (facts.days().provisionalInPart() != null) {
        return LegalState.Why.PROVISIONAL_IN_PART;
      }
      return switch (facts.applying()) {
        case null -> LegalState.Why.NO_DATES;
        case Applying.SetBy _ -> LegalState.Why.A_CLAUSE_SETS_THE_DAY;
        case Applying.InForce _ -> LegalState.Why.IN_FORCE_ONLY;
        case Applying.FromMoreThanOneDay _ ->
            facts.days().last() == null
                ? LegalState.Why.ONE_MORE_DAY
                : LegalState.Why.BETWEEN_THE_PARTS;
        case Applying.From one ->
            throw new IllegalStateException("The data tells the state of " + one);
      };
    }
  }

  /**
   * The states that give how an amending act stands are those of its changes.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-state-on-a-day.feature" region="an-act-with-no-changed-place-is-one-change"
   * }
   *
   * @param changes the states of each change of the act, from the days that Cellar gives for its
   *     place. Empty if Cellar lists no changed place.
   */
  record AnActWithNoChangedPlaceIsOneChange(
      Periods<LegalState> whole, List<Periods<LegalState>> changes)
      implements Rule<List<Periods<LegalState>>> {
    AnActWithNoChangedPlaceIsOneChange {
      changes = List.copyOf(changes);
    }

    @Override
    public List<Periods<LegalState>> answer() {
      return changes.isEmpty() ? List.of(whole) : changes;
    }
  }
}
