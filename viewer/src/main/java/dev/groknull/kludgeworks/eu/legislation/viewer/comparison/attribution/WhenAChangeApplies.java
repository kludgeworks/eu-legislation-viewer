// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability.Applies;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability.Corrects;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The rules of the feature "When a change applies" that are alone at their question. A rule reads
 * facts and gives one new fact. It does not call another rule: {@link WhenItApplies} asks the
 * rules. The date itself comes from the dates of the act: the catalogue's rule date-from-the-act.
 */
public final class WhenAChangeApplies {

  private WhenAChangeApplies() {}

  /**
   * The sidenote names the clause of the act that sets the date. The acts that amended that clause
   * moved the date, and the sidenote names them. If Cellar does not know the day and names no
   * clause, the sidenote says nothing of when the change applies.
   *
   * <p>The answer is when the change applies, with the clause and the acts that moved the date. It
   * is empty if a clause sets the day and Cellar names no such clause.
   *
   * @param amending the act that made the change
   * @param applying when the act applies, as its dates tell
   */
  record TheClauseOfTheDate(ActIdentifier amending, Applying applying)
      implements Rule<Optional<Applicability>> {

    @Override
    public Optional<Applicability> answer() {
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
              amending,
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
   *
   * @param corrigendum the corrigendum
   * @param corrected the act that it corrects
   * @param datesOfTheCorrectedAct the dates of that act
   * @param firstIn the day of the first text between the two days that has the corrigendum. Null if
   *     none has it.
   */
  record CorrigendumCorrectsFromTheStart(
      ActIdentifier corrigendum,
      ActIdentifier corrected,
      List<ActDate> datesOfTheCorrectedAct,
      @Nullable LocalDate firstIn)
      implements Rule<Corrects> {
    CorrigendumCorrectsFromTheStart {
      datesOfTheCorrectedAct = List.copyOf(datesOfTheCorrectedAct);
    }

    @Override
    public Corrects answer() {
      var dated = datesOfTheCorrectedAct.stream().filter(date -> date.date() != null).toList();
      var applying =
          dated.stream().filter(date -> date.kind() != ActDate.Kind.ENTRY_INTO_FORCE).toList();
      var start =
          (applying.isEmpty() ? dated : applying)
              .stream().map(ActDate::date).filter(Objects::nonNull).min(Comparator.naturalOrder());
      return new Corrects(corrigendum, corrected, start.orElse(null), firstIn);
    }
  }
}
