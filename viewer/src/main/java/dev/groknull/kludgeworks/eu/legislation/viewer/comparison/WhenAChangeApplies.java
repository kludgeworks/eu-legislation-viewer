// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability.Applies;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability.Corrects;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * The rules of the feature "When a change applies". Each is alone at its question. A rule reads
 * facts and gives one new fact. It does not call another rule: {@link WhenItApplies} asks the
 * rules. The date itself comes from the dates of the act: the catalogue's rule date-from-the-act.
 */
public final class WhenAChangeApplies {

  private WhenAChangeApplies() {}

  /**
   * Cellar can give a day for the change at the occurrence. That day can give the date only if it
   * is after the earlier text. A day that is not after it is stale: the earlier text does not have
   * the change, so the change does not apply from that day.
   *
   * <p>The answer is the days of Cellar for the change that are not stale.
   */
  @Kludgement(group = RuleGroup.WHEN_A_CHANGE_APPLIES, name = "a-stale-day-of-cellar")
  static final class AStaleDayOfCellar implements Rule<AStaleDayOfCellar.Facts, Set<LocalDate>> {

    /**
     * The facts that the rule reads.
     *
     * @param amendments Cellar's amendments of the occurrence
     * @param amending the act that made the change
     * @param from the version of the earlier text
     */
    record Facts(List<Amendment> amendments, ActIdentifier amending, Version from) {
      Facts {
        amendments = List.copyOf(amendments);
      }
    }

    @Override
    public Set<LocalDate> answer(AStaleDayOfCellar.Facts facts) {
      return facts.amendments().stream()
          .filter(amendment -> amendment.act().equals(facts.amending()))
          .map(Amendment::from)
          .filter(Objects::nonNull)
          .filter(day -> day.isAfter(facts.from().date()))
          .collect(Collectors.toSet());
    }
  }

  /**
   * The sidenote names the clause of the act that sets the date. The acts that amended that clause
   * moved the date, and the sidenote names them. If Cellar does not know the day and names no
   * clause, the sidenote says nothing of when the change applies.
   *
   * <p>The answer is when the change applies, with the clause and the acts that moved the date. It
   * is empty if a clause sets the day and Cellar names no such clause.
   */
  @Kludgement(group = RuleGroup.WHEN_A_CHANGE_APPLIES, name = "the-clause-of-the-date")
  static final class TheClauseOfTheDate
      implements Rule<TheClauseOfTheDate.Facts, Optional<Applicability>> {

    /**
     * The facts that the rule reads.
     *
     * @param amending the act that made the change
     * @param applying when the act applies, as its dates tell
     */
    record Facts(ActIdentifier amending, Applying applying) {}

    @Override
    public Optional<Applicability> answer(TheClauseOfTheDate.Facts facts) {
      var applying = facts.applying();
      var provisions = new LinkedHashSet<ActDate.Provision>();
      var amendedBy = new LinkedHashSet<ActIdentifier>();
      var setBy = new LinkedHashSet<ActIdentifier>();
      for (var date : applying.dates()) {
        provisions.addAll(date.clause().provisions());
        amendedBy.addAll(date.clause().amendedBy());
        setBy.addAll(date.clause().setBy());
      }
      if (applying instanceof Applying.SetBy && provisions.isEmpty()) {
        return Optional.empty();
      }
      return Optional.of(
          new Applies(
              facts.amending(),
              applying,
              List.copyOf(provisions),
              List.copyOf(amendedBy),
              List.copyOf(setBy)));
    }
  }

  /**
   * A corrigendum corrects its act from the start. The start is the earliest day from which the act
   * applies, or the entry into force if the act has no day of application. The sidenote also names
   * the first text between the two days that has the corrigendum.
   */
  @Kludgement(group = RuleGroup.WHEN_A_CHANGE_APPLIES, name = "corrigendum-corrects-from-the-start")
  static final class CorrigendumCorrectsFromTheStart
      implements Rule<CorrigendumCorrectsFromTheStart.Facts, Corrects> {

    /**
     * The facts that the rule reads.
     *
     * @param corrigendum the corrigendum
     * @param corrected the act that it corrects
     * @param datesOfTheCorrectedAct the dates of that act
     * @param firstIn the day of the first text between the two days that has the corrigendum. Null
     *     if none has it.
     */
    record Facts(
        ActIdentifier corrigendum,
        ActIdentifier corrected,
        List<ActDate> datesOfTheCorrectedAct,
        @Nullable LocalDate firstIn) {
      Facts {
        datesOfTheCorrectedAct = List.copyOf(datesOfTheCorrectedAct);
      }
    }

    @Override
    public Corrects answer(CorrigendumCorrectsFromTheStart.Facts facts) {
      var dated =
          facts.datesOfTheCorrectedAct().stream().filter(date -> date.date() != null).toList();
      var applying =
          dated.stream().filter(date -> date.kind() != ActDate.Kind.ENTRY_INTO_FORCE).toList();
      var start =
          (applying.isEmpty() ? dated : applying)
              .stream().map(ActDate::date).filter(Objects::nonNull).min(Comparator.naturalOrder());
      return new Corrects(
          facts.corrigendum(), facts.corrected(), start.orElse(null), facts.firstIn());
    }
  }
}
