// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * The feature "When an act applies": the types that its rules give, and one function for each rule
 * that is applied when the dates are read from Cellar:
 *
 * <ul>
 *   <li>a-later-act-amended-or-set-the-date
 *   <li>a-day-the-member-states-apply-a-directive
 *   <li>a-corrected-date-moves-its-amendments
 *   <li>a-date-checked-against-the-text
 * </ul>
 *
 * <p>The other rules are classes: {@link DateForAPart}, {@link WholeActAppliesFrom}, {@link
 * ADayTheActCanApplyFrom} and {@link DateFromTheAct}. {@link DatesOfAnAct} asks them.
 *
 * <p>The rules about how the viewer reads Cellar's dates are in the infra that reads them ({@code
 * CellarDates}). The domain gets only its own types from there.
 */
public final class WhenAnActApplies {

  private WhenAnActApplies() {}

  /** Returns the dates of {@code dates} that are for the whole act ({@link DateForAPart}). */
  public static List<ActDate> forTheWholeAct(List<ActDate> dates) {
    return CatalogueRuleBook.seam(DateForAPart.class).answer(dates);
  }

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
   * and nor is a day whose purpose Cellar does not tell.
   *
   * @param day what the Member States do by the day
   * @return whether the day is a date of the directive
   */
  @Kludgement(
      group = RuleGroup.WHEN_AN_ACT_APPLIES,
      name = "a-day-the-member-states-apply-a-directive")
  public static boolean isADateOfTheDirective(Transposition day) {
    return day == Transposition.APPLY;
  }

  /**
   * When the check against the text corrects a date of an act, the amendments of the act that
   * Cellar dates from the day of that date apply from the corrected day. If the dates of the act on
   * that day get different corrected days, the amendments keep Cellar's day: nothing tells which
   * day is theirs.
   *
   * @param cellarDay the day from which Cellar dates the amendments
   * @param checkedDays the days, after the check, of the act's dates that Cellar has on {@code
   *     cellarDay}
   * @return the day from which the amendments apply
   */
  @Kludgement(group = RuleGroup.WHEN_AN_ACT_APPLIES, name = "a-corrected-date-moves-its-amendments")
  public static LocalDate dayOfTheAmendments(LocalDate cellarDay, Set<LocalDate> checkedDays) {
    return checkedDays.size() == 1 ? checkedDays.iterator().next() : cellarDay;
  }

  /**
   * A later act that Cellar names for a date amended the date, if it is one of the acts that amend
   * the act of the date. For example, 2020/910 replaces "31 December 2020" in Article 2 of
   * 2019/103. Else it set a day that the clause left to it: Decision 2023/201 sets the day from
   * which 2018/1862 applies. Cellar's comment is the same for the two.
   *
   * @param named the later acts that Cellar's comment on the date names, in its order
   * @param amending the acts that amend the act of the date
   */
  @Kludgement(group = RuleGroup.WHEN_AN_ACT_APPLIES, name = "a-later-act-amended-or-set-the-date")
  public static LaterActs aLaterActAmendedOrSetTheDate(
      List<ActIdentifier> named, Set<ActIdentifier> amending) {
    return new LaterActs(
        named.stream().filter(amending::contains).toList(),
        named.stream().filter(each -> !amending.contains(each)).toList());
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

  /**
   * Returns whether {@code date} has a publication-anchored clause whose computed day ({@code
   * published + days}) disagrees with Cellar's stored day.
   */
  public static boolean contradictsPublication(ActDate date, @Nullable LocalDate published) {
    if (date.date() == null
        || date.clause().from() != ActDate.Anchor.PUBLICATION
        || published == null) {
      return false;
    }
    return !date.date().equals(fromPublicationClause(date, published));
  }

  private static LocalDate fromPublicationClause(ActDate date, LocalDate published) {
    int days = date.clause().days() == null ? 0 : date.clause().days();
    return published.plusDays(days);
  }

  /**
   * Checks a publication-anchored {@code ActDate} against the Official Journal publication date
   * {@code published}. When Cellar's stored date disagrees with {@code published + days}, the
   * classified formula from the enacted text settles the conflict: confirming the clause uses
   * {@link ActDate.Source#CLAUSE_AND_JOURNAL}, confirming Cellar's date keeps {@link
   * ActDate.Source#CELLAR}, naming another date or offset uses {@link ActDate.Source#TEXT}, and
   * anything unclassified keeps Cellar's date as {@link ActDate.Source#NOT_CONFIRMED}.
   */
  @Kludgement(group = RuleGroup.WHEN_AN_ACT_APPLIES, name = "a-date-checked-against-the-text")
  public static ActDate resolveAgainstEnactedText(
      ActDate date, @Nullable LocalDate published, @Nullable EnactedDate enacted) {
    if (!contradictsPublication(date, published)) {
      return date;
    }
    var stored = Objects.requireNonNull(date.date());
    var fromClause = fromPublicationClause(date, Objects.requireNonNull(published));
    return switch (enacted) {
      case EnactedDate.OnPublication(int textDays) -> {
        var fromText = published.plusDays(textDays);
        if (fromText.equals(stored)) {
          yield date.resolved(stored, ActDate.Source.CELLAR);
        }
        if (fromText.equals(fromClause)) {
          yield date.resolved(fromClause, ActDate.Source.CLAUSE_AND_JOURNAL);
        }
        yield date.resolved(fromText, ActDate.Source.TEXT);
      }
      case EnactedDate.Fixed(LocalDate textDate) ->
          textDate.equals(stored)
              ? date.resolved(stored, ActDate.Source.CELLAR)
              : date.resolved(textDate, ActDate.Source.TEXT);
      case null, default -> date.resolved(stored, ActDate.Source.NOT_CONFIRMED);
    };
  }
}
