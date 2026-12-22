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
 * Asks the rule points about the dates of one act: its state on each day. It finds the facts that
 * the rules read and gives them to the points. It decides nothing about the law.
 */
@Service
public class DatesOfAnAct {

  private final PluginRegistry<StateRule, StateFacts> states;

  DatesOfAnAct(List<StateRule> states) {
    this.states = PluginRegistry.of(states);
  }

  /**
   * Returns the states of the act as its dates tell them, or of one change that it makes at a place
   * for which Cellar gives {@code placeDays}.
   */
  public Periods<LegalState> state(DatedAct act, Set<LocalDate> placeDays) {
    return states(act, act.applying(placeDays).orElse(null), null, null, List.of(), false);
  }

  /**
   * Returns the states of the act itself. It can apply in part, and after its end of validity it is
   * no longer in force.
   */
  public Periods<LegalState> state(DatedAct act, Act itself) {
    return states(
        act,
        act.applying(Set.of()).orElse(null),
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
