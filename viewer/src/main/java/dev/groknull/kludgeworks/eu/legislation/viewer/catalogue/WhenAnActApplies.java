// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The feature "When an act applies": the types that its rules give, and the rules that are alone at
 * their question when the dates are read from Cellar. The other rules are classes: {@link
 * DateForAPart}, {@link WholeActAppliesFrom}, {@link ADayTheActCanApplyFrom}, {@link
 * DateFromTheAct} and {@link ADateCheckedAgainstTheText}. {@link DatesOfAnAct} asks some of them.
 *
 * <p>The rules about how the viewer reads Cellar's dates are in the infra that reads them ({@code
 * CellarDates}). The domain gets only its own types from there.
 */
public final class WhenAnActApplies {

  private WhenAnActApplies() {}

  /** From which day a whole act applies, with the dates that tell it. */
  public sealed interface WholeAct {

    /** Returns the date from which the whole act applies, or empty if the data does not tell. */
    default Optional<ActDate> from() {
      return this instanceof From from ? Optional.of(from.date()) : Optional.empty();
    }

    /** The whole act applies from {@code date}. The date has the clause that sets it. */
    record From(ActDate date) implements WholeAct {}

    /**
     * The data does not tell from which day the whole act applies.
     *
     * @param why the reason
     * @param dates the dates that show it: the placeholder, or the days of the Member States
     */
    record NotKnown(Why why, List<ActDate> dates) implements WholeAct {
      public NotKnown {
        dates = List.copyOf(dates);
      }
    }

    /** Why the data does not tell from which day a whole act applies. */
    enum Why {
      /** A directive has only its entry into force: the Member States apply it. */
      DIRECTIVE_WITH_ONLY_ITS_ENTRY_INTO_FORCE,
      /** Cellar has a placeholder for the date. */
      PLACEHOLDER,
      /** The Member States apply the directive from more than one day. */
      MORE_THAN_ONE_DAY,
      /** Cellar gives no date for the whole act. */
      NO_DATE
    }
  }

  /**
   * The later acts that Cellar names for a date of an act.
   *
   * @param amendedBy the acts that amended the date
   * @param setBy the acts that set a day that the clause left to them
   */
  public record LaterActs(List<ActIdentifier> amendedBy, List<ActIdentifier> setBy) {
    public LaterActs {
      amendedBy = List.copyOf(amendedBy);
      setBy = List.copyOf(setBy);
    }
  }

  /** What the Member States do by a day of transposition of a directive, as Cellar tells it. */
  public enum Transposition {
    /** They apply their measures from the day. */
    APPLY,
    /** They adopt their measures by the day. */
    ADOPT,
    /** Cellar does not tell. */
    NOT_TOLD
  }

  /**
   * Of the days of transposition of a directive, only a day from which the Member States apply
   * their measures is a date of the directive. For example, they apply 2019/2034 from 26 March 2020
   * and 26 June 2021. The day by which they adopt their measures is not a date of the directive,
   * and nor is a day whose purpose Cellar does not tell. The facts are what the Member States do by
   * the day. The answer is whether the day is a date of the directive.
   */
  @Kludgement(
      group = RuleGroup.WHEN_AN_ACT_APPLIES,
      name = "a-day-the-member-states-apply-a-directive")
  public static final class ADayTheMemberStatesApplyADirective
      implements Rule<Transposition, Boolean> {

    @Override
    public Boolean answer(Transposition day) {
      return day == Transposition.APPLY;
    }
  }

  /**
   * When the check against the text corrects a date of an act, the amendments of the act that
   * Cellar dates from the day of that date apply from the corrected day. If the dates of the act on
   * that day get different corrected days, the amendments keep Cellar's day: nothing tells which
   * day is theirs. The answer is the day from which the amendments apply.
   */
  @Kludgement(group = RuleGroup.WHEN_AN_ACT_APPLIES, name = "a-corrected-date-moves-its-amendments")
  public static final class ACorrectedDateMovesItsAmendments
      implements Rule<ACorrectedDateMovesItsAmendments.Facts, LocalDate> {

    /**
     * The facts that the rule reads.
     *
     * @param cellarDay the day from which Cellar dates the amendments
     * @param checkedDays the days, after the check, of the act's dates that Cellar has on {@code
     *     cellarDay}
     */
    public record Facts(LocalDate cellarDay, Set<LocalDate> checkedDays) {
      public Facts {
        checkedDays = Set.copyOf(checkedDays);
      }
    }

    @Override
    public LocalDate answer(ACorrectedDateMovesItsAmendments.Facts facts) {
      return facts.checkedDays().size() == 1
          ? facts.checkedDays().iterator().next()
          : facts.cellarDay();
    }
  }

  /**
   * A later act that Cellar names for a date amended the date, if it is one of the acts that amend
   * the act of the date. For example, 2020/910 replaces "31 December 2020" in Article 2 of
   * 2019/103. Else it set a day that the clause left to it: Decision 2023/201 sets the day from
   * which 2018/1862 applies. Cellar's comment is the same for the two.
   */
  @Kludgement(group = RuleGroup.WHEN_AN_ACT_APPLIES, name = "a-later-act-amended-or-set-the-date")
  public static final class ALaterActAmendedOrSetTheDate
      implements Rule<ALaterActAmendedOrSetTheDate.Facts, LaterActs> {

    /**
     * The facts that the rule reads.
     *
     * @param named the later acts that Cellar's comment on the date names, in its order
     * @param amending the acts that amend the act of the date
     */
    public record Facts(List<ActIdentifier> named, Set<ActIdentifier> amending) {
      public Facts {
        named = List.copyOf(named);
        amending = Set.copyOf(amending);
      }
    }

    @Override
    public LaterActs answer(ALaterActAmendedOrSetTheDate.Facts facts) {
      return new LaterActs(
          facts.named().stream().filter(facts.amending()::contains).toList(),
          facts.named().stream().filter(each -> !facts.amending().contains(each)).toList());
    }
  }

  /**
   * What the enacted text of an act states about when it enters into force or applies, fetched only
   * when Cellar's stored date and publication-anchored clause contradict one another.
   */
  public sealed interface EnactedDate {

    /** Enters into force or applies {@code daysAfter} days after Official Journal publication. */
    record OnPublication(int daysAfter) implements EnactedDate {}

    /** Enters into force or applies on an explicit fixed or retroactive date named in the text. */
    record Fixed(LocalDate date) implements EnactedDate {}

    /** The enacted text matched no classified formula or was unavailable in a parsed language. */
    record Unknown() implements EnactedDate {}
  }
}
