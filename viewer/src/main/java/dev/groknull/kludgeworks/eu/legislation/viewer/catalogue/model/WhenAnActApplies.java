// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;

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
    @ValueObject
    record From(ActDate date) implements WholeAct {}

    /**
     * The data does not tell from which day the whole act applies.
     *
     * @param dates the dates that show it: the placeholder, or the days of the Member States
     */
    @ValueObject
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
   * @param setBy the acts that set a day that the clause left to them
   */
  @ValueObject
  public record LaterActs(List<ActIdentifier> amendedBy, List<ActIdentifier> setBy) {
    public LaterActs {
      amendedBy = List.copyOf(amendedBy);
      setBy = List.copyOf(setBy);
    }
  }

  /**
   * If the dates of the act on the day of the amendments get different corrected days, nothing
   * tells which of them is the day of the amendments. The answer is the day from which the
   * amendments apply.
   *
   * {@snippet
   *  lang="properties" file="catalogue/when-an-act-applies.feature" region="a-corrected-date-moves-its-amendments"
   * }
   *
   * @param checkedDays the days, after the check, of the act's dates that Cellar has on {@code
   *     cellarDay}
   */
  public record ACorrectedDateMovesItsAmendments(LocalDate cellarDay, Set<LocalDate> checkedDays)
      implements Rule<LocalDate> {

    public ACorrectedDateMovesItsAmendments {
      checkedDays = Set.copyOf(checkedDays);
    }

    @Override
    public LocalDate answer() {
      return checkedDays.size() == 1 ? checkedDays.iterator().next() : cellarDay;
    }
  }

  /**
   * {@snippet
   *  lang="properties" file="catalogue/when-an-act-applies.feature" region="a-later-act-amended-or-set-the-date"
   * }
   *
   * @param named the later acts that Cellar's comment on the date names, in its order
   */
  public record ALaterActAmendedOrSetTheDate(List<ActIdentifier> named, Set<ActIdentifier> amending)
      implements Rule<LaterActs> {

    public ALaterActAmendedOrSetTheDate {
      named = List.copyOf(named);
      amending = Set.copyOf(amending);
    }

    @Override
    public LaterActs answer() {
      return new LaterActs(
          named.stream().filter(amending::contains).toList(),
          named.stream().filter(each -> !amending.contains(each)).toList());
    }
  }

  /**
   * What the enacted text of an act states about when it enters into force or applies, fetched only
   * when Cellar's stored date and publication-anchored clause contradict one another.
   */
  public sealed interface EnactedDate {

    /** Enters into force or applies {@code daysAfter} days after Official Journal publication. */
    @ValueObject
    record OnPublication(int daysAfter) implements EnactedDate {}

    /** Enters into force or applies on an explicit fixed or retroactive date named in the text. */
    @ValueObject
    record Fixed(LocalDate date) implements EnactedDate {}

    /** The enacted text matched no classified formula or was unavailable in a parsed language. */
    @ValueObject
    record Unknown() implements EnactedDate {}
  }
}
