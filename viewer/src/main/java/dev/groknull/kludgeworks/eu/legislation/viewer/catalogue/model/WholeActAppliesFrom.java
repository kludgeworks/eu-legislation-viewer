// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies.WholeAct;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.core.annotation.Order;

/**
 * The rule point "from which day does a whole act apply". Each case of the rule is a class here.
 * The first case that is true for the act gives the answer.
 *
 * <ul>
 *   <li>A directive that has no date of application applies from the day from which the Member
 *       States apply it. For example, 2019/878 enters into force on 27 June 2019, and the Member
 *       States apply it from 29 December 2020.
 *   <li>A directive does not apply from its entry into force: the Member States apply it through
 *       their own measures. For example, 2015/2366 enters into force on 12 January 2016, and the
 *       Member States apply it from 13 January 2018. Cellar has that day only as the deadline for
 *       transposition, and that deadline is not always the day from which they apply it.
 *   <li>The data does not tell the day if Cellar does not know it. For example, 2019/413 applies
 *       from a date that its Article 3 sets by an event.
 *   <li>The data does not tell the day for a directive that the Member States apply from more than
 *       one day, because Cellar does not tell which day is for the whole directive. For example,
 *       they apply one point of 2019/2034 from 26 March 2020, and the rest from 26 June 2021.
 * </ul>
 */
@Kludgement(group = RuleGroup.WHEN_AN_ACT_APPLIES, name = "whole-act-applies-from")
public interface WholeActAppliesFrom extends Rule<WholeActAppliesFrom.Facts, WholeAct> {

  /**
   * The facts that the cases read.
   *
   * @param forTheWholeAct the dates of the act that are for the whole act
   * @param directive whether the act is a directive
   */
  @ValueObject
  record Facts(List<ActDate> forTheWholeAct, boolean directive) {
    public Facts {
      forTheWholeAct = List.copyOf(forTheWholeAct);
    }

    /** Returns the dates for the whole act that are of one of {@code kinds}. */
    List<ActDate> of(Set<ActDate.Kind> kinds) {
      return forTheWholeAct.stream().filter(date -> kinds.contains(date.kind())).toList();
    }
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

  /**
   * An act applies from its date of application, or of taking effect. If Cellar has a placeholder
   * for the date, the act has no such day.
   */
  @Order(10)
  final class ApplicationOrTakingEffect implements WholeActAppliesFrom {
    private static final Set<ActDate.Kind> KINDS =
        EnumSet.of(ActDate.Kind.APPLICATION, ActDate.Kind.TAKING_EFFECT);

    @Override
    public boolean supports(Facts facts) {
      return !facts.of(KINDS).isEmpty();
    }

    @Override
    public WholeAct answer(Facts facts) {
      return firstDay(facts.of(KINDS));
    }
  }

  /**
   * Else a directive applies from the one day from which the Member States apply it. If Cellar has
   * a placeholder for the day, or gives more than one day, the directive has no such day.
   */
  @Order(20)
  final class ADayOfTransposition implements WholeActAppliesFrom {
    private static final Set<ActDate.Kind> KINDS = EnumSet.of(ActDate.Kind.TRANSPOSITION);

    @Override
    public boolean supports(Facts facts) {
      return !facts.of(KINDS).isEmpty();
    }

    @Override
    public WholeAct answer(Facts facts) {
      var found = facts.of(KINDS);
      var first = firstDay(found);
      return first instanceof WholeAct.From && found.size() > 1
          ? new WholeAct.NotKnown(WholeAct.Why.MORE_THAN_ONE_DAY, found)
          : first;
    }
  }

  /**
   * Else a directive has no such day: with only its entry into force, the Member States apply it.
   */
  @Order(30)
  final class ADirectiveWithOnlyItsEntryIntoForce implements WholeActAppliesFrom {
    @Override
    public boolean supports(Facts facts) {
      return facts.directive();
    }

    @Override
    public WholeAct answer(Facts facts) {
      return new WholeAct.NotKnown(
          WholeAct.Why.DIRECTIVE_WITH_ONLY_ITS_ENTRY_INTO_FORCE, facts.forTheWholeAct());
    }
  }

  /**
   * Else an act that is not a directive applies from its entry into force. If Cellar has a
   * placeholder for the date, the act has no such day.
   */
  @Order(40)
  final class EntryIntoForce implements WholeActAppliesFrom {
    private static final Set<ActDate.Kind> KINDS = EnumSet.of(ActDate.Kind.ENTRY_INTO_FORCE);

    @Override
    public boolean supports(Facts facts) {
      return !facts.of(KINDS).isEmpty();
    }

    @Override
    public WholeAct answer(Facts facts) {
      return firstDay(facts.of(KINDS));
    }
  }

  /** Else the data does not tell from which day the whole act applies: Cellar gives no date. */
  @Order(50)
  final class NoDate implements WholeActAppliesFrom {
    @Override
    public WholeAct answer(Facts facts) {
      return new WholeAct.NotKnown(WholeAct.Why.NO_DATE, List.of());
    }
  }
}
