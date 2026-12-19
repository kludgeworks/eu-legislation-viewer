// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static java.util.function.Predicate.not;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.LegalState;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.Stands;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * The history of an act on a day, or between two days, as the rules give it: the state of the act
 * itself, its amending acts with how each stands, and its corrigenda. {@link Histories} gives it. A
 * page and the API show the same history: each only puts it into its own form. A fact that the page
 * shows is a component of this record or of its parts. Thus the API can give it too.
 *
 * @param act the act
 * @param reference how the act is cited and where it was published
 * @param language the language of the text whose changes count
 * @param day the day. With two days, it is the second day.
 * @param first the first of two days, before {@code day}. Null for one day.
 * @param today today, for the tense of the words and the links
 * @param state the state of the act itself on {@code day}. Null with two days.
 * @param repealedBy the acts that repealed the act, if its state is that it is no longer in force
 * @param dates the dates of the act itself, each with the clause that sets it
 * @param unknownDays the provisions that set a day from which the act applies, where Cellar does
 *     not know the day
 * @param amendingActs each amending act of the act, oldest first, as it stands on {@code day}
 * @param between the amending acts between the two days. Null with one day.
 * @param corrigenda the corrigenda of the act that correct the text in the language
 * @param overTime what the rules tell of the act for each day, which this history is read from
 */
public record History(
    Act act,
    Reference reference,
    Language language,
    LocalDate day,
    @Nullable LocalDate first,
    LocalDate today,
    @Nullable LegalState state,
    List<Reference> repealedBy,
    List<ActDate> dates,
    List<ActDate.Provision> unknownDays,
    List<AmendingAct> amendingActs,
    @Nullable Between between,
    List<Corrigendum> corrigenda,
    ActOverTime overTime) {

  public History {
    repealedBy = List.copyOf(repealedBy);
    dates = List.copyOf(dates);
    unknownDays = List.copyOf(unknownDays);
    amendingActs = List.copyOf(amendingActs);
    corrigenda = List.copyOf(corrigenda);
  }

  /**
   * Returns this history as the history of two days: {@code first} and the day of this history. It
   * has the amending acts between the two days.
   *
   * @param law the text and the law of the act over time, in the language
   */
  public History between(LocalDate first, LawOverTime law) {
    var earlier = law.on(first).shown();
    var later = law.on(day).shown();
    var found =
        TheHistoryOfAnAct.amendingActsBetweenTwoDays(
            earlier == null || later == null ? null : act.integratedBetween(earlier, later),
            amendingActs.stream().map(AmendingAct::act).toList(),
            null);
    var between = found.map(Set::copyOf).orElseGet(Set::of);
    return new History(
        act,
        reference,
        language,
        day,
        first,
        today,
        null,
        List.of(),
        dates,
        unknownDays,
        amendingActs,
        new Between(
            found.isPresent(),
            amendingActs.stream().filter(each -> between.contains(each.act())).toList()),
        corrigenda,
        overTime);
  }

  /** Returns the amending acts that the history is of: those between the two days, else all. */
  public List<AmendingAct> shown() {
    return between == null ? amendingActs : between.acts();
  }

  /**
   * How an act is cited and where it was published.
   *
   * @param act the act
   * @param cited how it is cited, for example "2022/1190" or "Reg. (EC) 272/2009"
   * @param title its title, or null if Cellar has none
   * @param journal its place in the Official Journal, or null if Cellar does not say
   * @param eurLex its address on EUR-Lex, in the language of the history
   */
  public record Reference(
      ActIdentifier act,
      String cited,
      @Nullable Title title,
      Publication.@Nullable Journal journal,
      URI eurLex) {

    /**
     * Returns how {@code each} is cited and where it was published. {@code each} is {@code base},
     * an act that amends it, or an act that its versions integrate. The title is in {@code
     * language} if Cellar has it in that language. If not, it is in English.
     */
    public static Reference of(Act base, ActIdentifier each, Language language) {
      var publication = base.publication(each);
      var titled =
          publication.flatMap(found -> found.title(language)).isPresent() ? language : Language.ENG;
      return new Reference(
          each,
          base.cited(each),
          publication
              .flatMap(found -> found.title(titled))
              .map(text -> new Title(text, titled))
              .orElse(null),
          publication.map(Publication::journal).orElse(null),
          base.eurLex(each, language));
    }
  }

  /**
   * The title of an act.
   *
   * @param text the title
   * @param language its language
   */
  public record Title(String text, Language language) {}

  /**
   * An amending act, as it stands on the day.
   *
   * @param act the amending act
   * @param reference how it is cited and where it was published
   * @param stands its state as a whole, and how many of its changes are in each state
   * @param applying when it applies, as its dates tell. Null if Cellar has no dates of it.
   * @param changes its changes to the text in the language
   */
  public record AmendingAct(
      ActIdentifier act,
      Reference reference,
      Stands stands,
      @Nullable Applying applying,
      List<Amendment> changes) {
    public AmendingAct {
      changes = List.copyOf(changes);
    }
  }

  /**
   * The amending acts between two days.
   *
   * @param textOnTheFirstDay whether the act has a text on the first day. If not, no acts are
   *     between the days.
   * @param acts the amending acts between the days, oldest first
   */
  public record Between(boolean textOnTheFirstDay, List<AmendingAct> acts) {
    public Between {
      acts = List.copyOf(acts);
    }
  }

  /**
   * A corrigendum of the act.
   *
   * @param act the corrigendum
   * @param reference how it is cited and where it was published
   * @param changes the places that it corrects in the text in the language
   */
  public record Corrigendum(ActIdentifier act, Reference reference, List<Amendment> changes) {
    public Corrigendum {
      changes = List.copyOf(changes);
    }

    /**
     * Returns the places that the corrigendum corrects, in words, each one time, in the order of
     * its changes. A change whose place has no words is not in the list.
     */
    public List<String> places() {
      return changes.stream()
          .map(change -> change.place().words())
          .filter(not(String::isEmpty))
          .distinct()
          .toList();
    }
  }
}
