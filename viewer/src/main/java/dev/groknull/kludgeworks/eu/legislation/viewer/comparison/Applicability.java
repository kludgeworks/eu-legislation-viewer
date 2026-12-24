// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.DatesOfAnAct;
import java.time.LocalDate;
import java.util.List;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * From when a change that an act made to a difference applies, as the sidenote of the difference
 * dates it. ELI calls this the date of applicability. The date comes from the dates of the act that
 * made the change, never from the date of a version. {@code WhenItApplies} finds it.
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
}
