// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The feature "The versions of an act": its rules that are alone at their question. The rule of the
 * original text is the rule point {@link TheOriginalTextOfAnAct}. A rule reads facts and gives one
 * new fact. It does not call another rule: {@link TheVersions} asks the rules.
 */
public final class TheVersionsOfAnAct {

  private TheVersionsOfAnAct() {}

  /**
   * No other language takes the place of a missing language. Each language version of an act is
   * authentic by itself, so the text in one language is not the text in another language. A version
   * is in a language only if Cellar has the Formex of the version in that language ({@link
   * Version#languages}). A version without the language is passed over: the reader goes from the
   * version before it to the version after it. For example, the consolidations of 185/2010 before 1
   * March 2015 have no Croatian. The answer is the versions in the language, in the same order, or
   * none if no version is in it.
   */
  @Kludgement(group = RuleGroup.THE_VERSIONS_OF_AN_ACT, name = "no-other-language-replaces-it")
  static final class NoOtherLanguageReplacesIt
      implements Rule<NoOtherLanguageReplacesIt.Facts, List<Version>> {

    /**
     * The facts that the rule reads.
     *
     * @param versions the versions of an act, in the order of their dates
     * @param language the language of the reader
     */
    @ValueObject
    record Facts(List<Version> versions, Language language) {
      Facts {
        versions = List.copyOf(versions);
      }
    }

    @Override
    public List<Version> answer(NoOtherLanguageReplacesIt.Facts facts) {
      return facts.versions().stream()
          .filter(v -> v.languages().contains(facts.language()))
          .toList();
    }
  }

  /**
   * Today is the day in Brussels: the EU adopts its acts there, and the Official Journal dates them
   * there. So near midnight, today can be another day for the reader. The facts are the instant
   * from the clock.
   */
  @Kludgement(group = RuleGroup.THE_VERSIONS_OF_AN_ACT, name = "today-is-the-day-in-brussels")
  static final class TodayIsTheDayInBrussels implements Rule<Instant, LocalDate> {
    private static final ZoneId BRUSSELS = ZoneId.of("Europe/Brussels");

    @Override
    public LocalDate answer(Instant now) {
      return LocalDate.ofInstant(now, BRUSSELS);
    }
  }
}
