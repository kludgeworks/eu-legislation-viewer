// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleForm;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Periods.Period;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.Order;

/**
 * The feature "The state on a day". Each state has one rule, a class of the rule point {@link
 * StateRule}, which gives the days of that state. A rule reads facts and gives one new fact. On a
 * day, one rule is true and the others are not: {@link DatesOfAnAct} asks the rules and checks it.
 * A {@link LegalState} has the state and the facts that give it: a page puts them into words, and
 * does not look them up again.
 */
public final class TheStateOnADay {

  private TheStateOnADay() {}

  /** The state of an act, or of one change, on a day, with the facts that give it. */
  public sealed interface LegalState {

    /** Returns the state. */
    State state();

    /** The day is after the end of validity of the act. */
    record NoLongerInForce(LocalDate endOfValidity, List<ActIdentifier> repealedBy)
        implements LegalState {
      public NoLongerInForce {
        repealedBy = List.copyOf(repealedBy);
      }

      @Override
      public State state() {
        return State.NO_LONGER_IN_FORCE;
      }
    }

    /**
     * The day is before the entry into force of the act, and before the day from which it applies
     * provisionally, if it has one.
     *
     * @param entryIntoForce its entry into force, or null if Cellar does not give it
     * @param provisionallyFrom the day from which it applies provisionally, or null if it does not
     */
    record NotInForce(@Nullable LocalDate entryIntoForce, @Nullable LocalDate provisionallyFrom)
        implements LegalState {
      @Override
      public State state() {
        return State.NOT_IN_FORCE;
      }
    }

    /** The act is in force, and does not apply yet. */
    record NotApplying(Applying applying) implements LegalState {
      @Override
      public State state() {
        return State.NOT_APPLYING;
      }
    }

    /**
     * The act applies in part: a part of it applies, and the whole act does not apply yet. Only an
     * act on its own has this state.
     *
     * @param applying when the act applies
     * @param inFull the date from which the whole act applies, with the clause that sets it. It has
     *     a day.
     */
    record InPart(Applying applying, ActDate inFull) implements LegalState {
      public InPart {
        Objects.requireNonNull(inFull.date(), "an act that applies in part has the day it ends");
      }

      @Override
      public State state() {
        return State.IN_PART;
      }

      /** Returns the day from which the whole act applies. */
      public LocalDate inFullFrom() {
        return Objects.requireNonNull(inFull.date());
      }
    }

    /** The act, or the change, applies. */
    record Applies(Applying applying) implements LegalState {
      @Override
      public State state() {
        return State.APPLIES;
      }
    }

    /**
     * The act applies provisionally, before it enters into force. It is not in force.
     *
     * @param from the date from which it applies provisionally, with the clause that sets it. It
     *     has a day.
     * @param entryIntoForce its entry into force, or null if Cellar does not give it
     */
    record AppliesProvisionally(ActDate from, @Nullable LocalDate entryIntoForce)
        implements LegalState {
      public AppliesProvisionally {
        Objects.requireNonNull(from.date(), "a provisional application has its day");
      }

      @Override
      public State state() {
        return State.APPLIES_PROVISIONALLY;
      }

      /** Returns the day from which the act applies provisionally. */
      public LocalDate day() {
        return Objects.requireNonNull(from.date());
      }
    }

    /**
     * The data does not tell the state.
     *
     * @param why the reason
     * @param applying when the act applies, as far as the data tells, or null if Cellar has no
     *     dates of the act
     */
    record NotKnown(Why why, @Nullable Applying applying) implements LegalState {
      @Override
      public State state() {
        return State.NOT_KNOWN;
      }
    }

    /** Why the data does not tell a state. */
    enum Why {
      /** Cellar has no dates of the act. */
      NO_DATES,
      /** A clause sets the day, for example by an event, and Cellar does not give it. */
      A_CLAUSE_SETS_THE_DAY,
      /** The act is in force, and the data does not say from when it applies. */
      IN_FORCE_ONLY,
      /** The act applies from more than one day, and Cellar does not tell the part. */
      BETWEEN_THE_PARTS,
      /** A clause sets one more day that Cellar does not give. */
      ONE_MORE_DAY,
      /**
       * The act applies provisionally in part, and the data does not tell if the change is in that
       * part.
       */
      PROVISIONAL_IN_PART
    }
  }

  /**
   * How an amending act stands on a day: its state as a whole, and how many of its changes are in
   * each state.
   */
  public record Stands(State state, int applies, int notApplying, int notKnown) {}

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
  public record Span(@Nullable LocalDate from, @Nullable LocalDate until) {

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
   * The rule point "which state is true on which days". Each state has one rule, which gives the
   * days of that state. On a day, one rule is true and the others are not: {@link DatesOfAnAct}
   * asks each rule that gives a period, and checks that the periods are in sequence.
   */
  @Kludgement(group = RuleGroup.THE_STATE_ON_A_DAY, form = RuleForm.EACH)
  interface StateRule extends Rule<StateFacts, Period<LegalState>> {

    /** Returns the days of the state of this rule. Empty if the state is true on no day. */
    Optional<Span> span(StateFacts facts);
  }

  /**
   * Before the entry into force of the act, the act is not in force. A change of the act is not in
   * force also. For example, 2016/679 on 1 May 2016. If the act applies provisionally before its
   * entry into force, this state ends on the day of the provisional application. For example,
   * 22026A00184 on 1 April 2026. For a change, it ends on the day from which the change applies
   * provisionally, or, if the data does not tell that day, on the first day from which the act
   * applies provisionally. The period is empty if Cellar gives neither the entry into force nor a
   * day of provisional application.
   */
  @Kludgement(name = "not-yet-in-force")
  @Order(10)
  static final class NotYetInForce implements StateRule {
    @Override
    public Optional<Span> span(StateFacts facts) {
      var days = facts.days();
      var start =
          Span.earlier(
              Span.earlier(days.entryIntoForce(), days.provisional()), days.provisionalInPart());
      return start == null ? Optional.empty() : Span.of(null, Span.earlier(start, days.until()));
    }

    @Override
    public boolean supports(StateFacts facts) {
      return span(facts).isPresent();
    }

    @Override
    public Period<LegalState> answer(StateFacts facts) {
      var days = facts.days();
      return period(
          span(facts).orElseThrow(),
          new LegalState.NotInForce(days.entryIntoForce(), days.provisional()));
    }
  }

  /**
   * From the day from which the whole act applies provisionally until its entry into force, the act
   * applies provisionally. It is not in force. If Cellar does not give the entry into force, the
   * state has no end. For example, 22026A00184 from 1 May 2026. A change applies provisionally from
   * the day that Cellar gives for it, if the act applies provisionally from that day. For example,
   * the change of 22005A0210(01) at Article 17(4) of Annex III to 22002A1230(01), from 16 December
   * 2004. The period is empty if the act does not apply provisionally before its entry into force.
   */
  @Kludgement(name = "applies-provisionally")
  @Order(20)
  static final class AppliesProvisionallyRule implements StateRule {
    @Override
    public Optional<Span> span(StateFacts facts) {
      var days = facts.days();
      return days.provisional() == null
          ? Optional.empty()
          : Span.of(days.provisional(), Span.earlier(days.entryIntoForce(), days.until()));
    }

    @Override
    public boolean supports(StateFacts facts) {
      return span(facts).isPresent();
    }

    @Override
    public Period<LegalState> answer(StateFacts facts) {
      return period(
          span(facts).orElseThrow(),
          new LegalState.AppliesProvisionally(
              Objects.requireNonNull(facts.provisional()), facts.days().entryIntoForce()));
    }
  }

  /**
   * After its end of validity, an act is no longer in force: a later act repealed it, or it
   * expired. Only an act on its own has this state. For example, 185/2010 from 15 November 2015.
   * The period is empty if the act has no end of validity.
   */
  @Kludgement(name = "no-longer-in-force")
  @Order(30)
  static final class NoLongerInForceRule implements StateRule {
    @Override
    public Optional<Span> span(StateFacts facts) {
      var days = facts.days();
      return days.endOfValidity() == null
          ? Optional.empty()
          : Optional.of(new Span(days.until(), null));
    }

    @Override
    public boolean supports(StateFacts facts) {
      return span(facts).isPresent();
    }

    @Override
    public Period<LegalState> answer(StateFacts facts) {
      return period(
          span(facts).orElseThrow(),
          new LegalState.NoLongerInForce(
              Objects.requireNonNull(facts.days().endOfValidity()), facts.repealedBy()));
    }
  }

  /**
   * The act is in force, and the day is on or after the last day from which it can apply. If it can
   * apply from one day, that day is the last day. If a clause sets one more day that Cellar does
   * not give, there is no last day. For example, 2016/679 from 25 May 2018. The period is empty if
   * there is no last day.
   */
  @Kludgement(name = "applies")
  @Order(40)
  static final class AppliesRule implements StateRule {
    @Override
    public Optional<Span> span(StateFacts facts) {
      var days = facts.days();
      return days.inForce()
          .filter(_ -> days.last() != null)
          .flatMap(inForce -> Span.of(Span.later(days.last(), inForce.from()), inForce.until()));
    }

    @Override
    public boolean supports(StateFacts facts) {
      return span(facts).isPresent();
    }

    @Override
    public Period<LegalState> answer(StateFacts facts) {
      return period(
          span(facts).orElseThrow(),
          new LegalState.Applies(Objects.requireNonNull(facts.applying())));
    }
  }

  /**
   * The act is in force, and the day is before the first day from which it can apply. For an act on
   * its own, no date for a part is on or before the day. For example, 2016/679 from 24 May 2016 to
   * 24 May 2018. The period is empty if the data gives no day from which it can apply.
   */
  @Kludgement(name = "does-not-apply-yet")
  @Order(50)
  static final class DoesNotApplyYet implements StateRule {
    @Override
    public Optional<Span> span(StateFacts facts) {
      var days = facts.days();
      return days.inForce()
          .filter(_ -> days.first() != null)
          .flatMap(inForce ->
              Span.of(
                  inForce.from(),
                  Span.earlier(Span.earlier(days.first(), days.part()), inForce.until())));
    }

    @Override
    public boolean supports(StateFacts facts) {
      return span(facts).isPresent();
    }

    @Override
    public Period<LegalState> answer(StateFacts facts) {
      return period(
          span(facts).orElseThrow(),
          new LegalState.NotApplying(Objects.requireNonNull(facts.applying())));
    }
  }

  /**
   * The act is in force. A date for a part is on or before the day, and the day is before the day
   * for the whole act. Only an act on its own has this state. If the data does not tell the day for
   * the whole act, a date for a part does not give this state. For example, 2018/1862 from 27
   * December 2018 to 6 March 2023. The period is empty if no part applies before the whole act.
   */
  @Kludgement(name = "applies-in-part")
  @Order(60)
  static final class AppliesInPart implements StateRule {
    @Override
    public Optional<Span> span(StateFacts facts) {
      var days = facts.days();
      return days.inForce()
          .filter(_ -> days.part() != null && days.last() != null)
          .flatMap(inForce ->
              Span.of(
                  Span.later(days.part(), inForce.from()),
                  Span.earlier(days.last(), inForce.until())));
    }

    @Override
    public boolean supports(StateFacts facts) {
      return span(facts).isPresent();
    }

    @Override
    public Period<LegalState> answer(StateFacts facts) {
      return period(
          span(facts).orElseThrow(),
          new LegalState.InPart(
              Objects.requireNonNull(facts.applying()), Objects.requireNonNull(facts.inFull())));
    }
  }

  /**
   * The act is in force, and the data does not tell if it applies. The viewer does not know the
   * state, and says so. It does not give a state that it must guess. This is true in each of these
   * cases:
   *
   * <ul>
   *   <li>The data gives no day from which it can apply. For example, a clause sets the day by an
   *       event.
   *   <li>The day is on or after the first day from which it can apply, and before the last.
   *   <li>A clause sets one more day that Cellar does not give, and the day is on or after the
   *       first day.
   * </ul>
   *
   * <p>A change of an act that applies provisionally in part has this state also if the data does
   * not tell if the change applies provisionally. The state starts on the first day from which the
   * act applies provisionally, before the act is in force. For example, the change of
   * 22005A0210(01) at Part A of Annex VII to 22002A1230(01), from 1 May 2004 to 31 October 2005.
   * The period is empty if the data tells the state on each day.
   */
  @Kludgement(name = "not-known")
  @Order(70)
  static final class NotKnownRule implements StateRule {
    @Override
    public Optional<Span> span(StateFacts facts) {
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
    public boolean supports(StateFacts facts) {
      return span(facts).isPresent();
    }

    @Override
    public Period<LegalState> answer(StateFacts facts) {
      var why =
          facts.days().provisionalInPart() == null
              ? why(facts)
              : LegalState.Why.PROVISIONAL_IN_PART;
      return period(span(facts).orElseThrow(), new LegalState.NotKnown(why, facts.applying()));
    }

    /** Returns why the data does not tell the state, if it is not a provisional application. */
    private static LegalState.Why why(StateFacts facts) {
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

  private static Period<LegalState> period(Span span, LegalState state) {
    return new Period<>(span.from(), span.until(), state);
  }

  /**
   * An amending act stands as its changes stand. It applies in part if a change applies and a
   * change does not apply yet. A change that applies provisionally applies. The act applies
   * provisionally if each change that applies applies provisionally. An act for which Cellar lists
   * no changed place counts as one change.
   *
   * @param changes the states of each change of the amending act
   * @param whole the states of the amending act as a whole, as its dates tell them
   * @return how the act stands, with the days on which it stands so
   */
  @Kludgement(group = RuleGroup.THE_STATE_ON_A_DAY, name = "the-state-of-an-amending-act")
  public static Periods<Stands> howAnAmendingActStands(
      List<Periods<LegalState>> changes, Periods<LegalState> whole) {
    var timelines = changes.isEmpty() ? List.of(whole) : changes;
    var starts = new TreeSet<LocalDate>();
    timelines.forEach(each -> starts.addAll(each.starts()));
    var first = starts.isEmpty() ? LocalDate.EPOCH : starts.first().minusDays(1);
    var stands = Periods.always(stands(timelines, first));
    starts.forEach(start -> stands.from(start, stands(timelines, start)));
    return stands.build();
  }

  private static Stands stands(List<Periods<LegalState>> timelines, LocalDate day) {
    var states = timelines.stream().map(each -> each.on(day).state()).toList();
    var applies = count(states, State.APPLIES) + count(states, State.APPLIES_PROVISIONALLY);
    var notApplying = count(states, State.NOT_APPLYING);
    var notKnown = count(states, State.NOT_KNOWN);
    return new Stands(
        whole(states, applies, notApplying, notKnown), applies, notApplying, notKnown);
  }

  private static State whole(List<State> states, int applies, int notApplying, int notKnown) {
    if (states.contains(State.NOT_IN_FORCE)) {
      return State.NOT_IN_FORCE;
    }
    if (applies > 0 && notApplying > 0) {
      return State.IN_PART;
    }
    if (notKnown > 0) {
      return State.NOT_KNOWN;
    }
    if (applies == 0) {
      return State.NOT_APPLYING;
    }
    return states.contains(State.APPLIES) ? State.APPLIES : State.APPLIES_PROVISIONALLY;
  }

  private static int count(List<State> states, State state) {
    return (int) states.stream().filter(v -> v == state).count();
  }
}
