// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Periods.Period;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.LegalState;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.StateRule;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.plugin.core.PluginRegistry;

/**
 * Asks the rule points about the dates of one act: from when it applies, and its state on each day.
 * It finds the facts that the rules read and gives them to the points. It decides nothing about the
 * law.
 */
@Service
public class DatesOfAnAct {

  private final DateForAPart dateForAPart;
  private final PluginRegistry<WholeActAppliesFrom, WholeActAppliesFrom.Facts> wholeAct;
  private final ADayTheActCanApplyFrom canApplyFrom;
  private final PluginRegistry<DateFromTheAct, DateFromTheAct.Facts> dateFromTheAct;
  private final PluginRegistry<StateRule, StateFacts> states;

  DatesOfAnAct(
      DateForAPart dateForAPart,
      List<WholeActAppliesFrom> wholeAct,
      ADayTheActCanApplyFrom canApplyFrom,
      List<DateFromTheAct> dateFromTheAct,
      List<StateRule> states) {
    this.dateForAPart = dateForAPart;
    this.wholeAct = PluginRegistry.of(wholeAct);
    this.canApplyFrom = canApplyFrom;
    this.dateFromTheAct = PluginRegistry.of(dateFromTheAct);
    this.states = PluginRegistry.of(states);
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
    var forTheWholeAct = dateForAPart.answer(dates);
    var wholeFacts = new WholeActAppliesFrom.Facts(forTheWholeAct, id.directive());
    var appliesFrom = wholeAct.getRequiredPluginFor(wholeFacts).answer(wholeFacts);
    var days = canApplyFrom.answer(new ADayTheActCanApplyFrom.Facts(dates, appliesFrom));
    return new DatedAct(id, dates, forTheWholeAct, appliesFrom, days);
  }

  /**
   * Returns when the act applies at a place for which Cellar gives {@code placeDays}. They are
   * empty for the act as a whole. The answer is empty if Cellar has no dates of the act, and the
   * place does not have one day.
   */
  public Optional<Applying> applying(DatedAct act, Set<LocalDate> placeDays) {
    var facts =
        new DateFromTheAct.Facts(act.dates(), act.appliesFrom(), act.canApplyFrom(), placeDays);
    return dateFromTheAct.getPluginFor(facts).map(rule -> rule.answer(facts));
  }

  /**
   * Returns the states of the act as its dates tell them, or of one change that it makes at a place
   * for which Cellar gives {@code placeDays}.
   */
  public Periods<LegalState> state(DatedAct act, Set<LocalDate> placeDays) {
    return states(act, applying(act, placeDays).orElse(null), null, null, List.of(), false);
  }

  /**
   * Returns the states of the act itself. It can apply in part, and after its end of validity it is
   * no longer in force.
   */
  public Periods<LegalState> state(DatedAct act, Act itself) {
    return states(
        act,
        applying(act, Set.of()).orElse(null),
        act.appliesFrom().from().orElse(null),
        itself.endOfValidity(),
        itself.repealedBy(),
        true);
  }

  /**
   * Returns the provisional application of the act itself on {@code day}: the act applies
   * provisionally, before it enters into force. Empty if it does not apply provisionally on that
   * day.
   */
  public Optional<LegalState.AppliesProvisionally> provisionallyOn(
      DatedAct act, Act itself, LocalDate day) {
    return state(act, itself).on(day) instanceof LegalState.AppliesProvisionally provisional
        ? Optional.of(provisional)
        : Optional.empty();
  }

  /**
   * Asks each rule of the state on a day that gives a period, and puts the periods in sequence.
   *
   * @throws IllegalStateException if the rules do not give one state for each day
   */
  private Periods<LegalState> states(
      DatedAct act,
      @Nullable Applying applying,
      @Nullable ActDate inFull,
      @Nullable LocalDate endOfValidity,
      List<ActIdentifier> repealedBy,
      boolean itself) {
    var facts = act.stateFacts(applying, inFull, endOfValidity, repealedBy, itself);
    var periods =
        states.getPluginsFor(facts).stream()
            .map(rule -> rule.answer(facts))
            .sorted(
                Comparator.comparing(
                    Period::from, Comparator.nullsFirst(Comparator.naturalOrder())))
            .toList();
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
