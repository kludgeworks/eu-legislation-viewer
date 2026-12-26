// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies.WholeAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * From which day does a whole act apply. The first case that is true for the act gives the answer.
 *
 * <ul>
 *   <li>A directive does not apply from its entry into force: the Member States apply it through
 *       their own measures. Cellar has the day from which they apply it only as the deadline for
 *       transposition, and that deadline is not always the day from which they apply it.
 *   <li>The data does not tell the day if Cellar does not know it.
 *   <li>The data does not tell the day for a directive that the Member States apply from more than
 *       one day, because Cellar does not tell which day is for the whole directive. For example,
 *       they apply one point of 2019/2034 from 26 March 2020, and the rest from 26 June 2021.
 * </ul>
 *
 * {@snippet
 *  lang="properties" file="catalogue/when-an-act-applies.feature" region="whole-act-applies-from"}
 */
public record WholeActAppliesFrom(List<ActDate> forTheWholeAct, boolean directive)
    implements Rule<WholeAct> {

  public WholeActAppliesFrom {
    forTheWholeAct = List.copyOf(forTheWholeAct);
  }

  @Override
  public WholeAct answer() {
    var application = of(EnumSet.of(ActDate.Kind.APPLICATION, ActDate.Kind.TAKING_EFFECT));
    if (!application.isEmpty()) {
      return firstDay(application);
    }
    var transposition = of(EnumSet.of(ActDate.Kind.TRANSPOSITION));
    if (!transposition.isEmpty()) {
      var first = firstDay(transposition);
      return first instanceof WholeAct.From && transposition.size() > 1
          ? new WholeAct.NotKnown(WholeAct.Why.MORE_THAN_ONE_DAY, transposition)
          : first;
    }
    if (directive) {
      return new WholeAct.NotKnown(
          WholeAct.Why.DIRECTIVE_WITH_ONLY_ITS_ENTRY_INTO_FORCE, forTheWholeAct);
    }
    var entryIntoForce = of(EnumSet.of(ActDate.Kind.ENTRY_INTO_FORCE));
    if (!entryIntoForce.isEmpty()) {
      return firstDay(entryIntoForce);
    }
    return new WholeAct.NotKnown(WholeAct.Why.NO_DATE, List.of());
  }

  /** Returns the dates for the whole act that are of one of {@code kinds}. */
  private List<ActDate> of(Set<ActDate.Kind> kinds) {
    return forTheWholeAct.stream().filter(date -> kinds.contains(date.kind())).toList();
  }

  /**
   * Returns the first day of {@code found}, or no day if Cellar has a placeholder for one of them.
   */
  private static WholeAct firstDay(List<ActDate> found) {
    if (found.stream().anyMatch(date -> date.date() == null)) {
      return new WholeAct.NotKnown(WholeAct.Why.PLACEHOLDER, found);
    }
    return new WholeAct.From(
        Collections.min(found, Comparator.comparing(date -> Objects.requireNonNull(date.date()))));
  }
}
