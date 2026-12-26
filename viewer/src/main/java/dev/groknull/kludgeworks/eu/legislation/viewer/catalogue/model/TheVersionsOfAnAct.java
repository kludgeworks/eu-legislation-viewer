// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * The feature "The versions of an act": its rules that are alone at their question. The rule of the
 * original text is {@link TheOriginalTextOfAnAct}.
 */
public final class TheVersionsOfAnAct {

  private TheVersionsOfAnAct() {}

  /**
   * Each language version of an act is authentic by itself, so the text in one language is not the
   * text in another language. {@link Version#languages} gives the languages of a version. The
   * answer is the versions in the language, in the same order, or none if no version is in it.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-versions-of-an-act.feature" region="no-other-language-replaces-it"
   * }
   *
   * @param versions the versions of an act, in the order of their dates
   */
  record NoOtherLanguageReplacesIt(List<Version> versions, Language language)
      implements Rule<List<Version>> {
    NoOtherLanguageReplacesIt {
      versions = List.copyOf(versions);
    }

    @Override
    public List<Version> answer() {
      return versions.stream().filter(v -> v.languages().contains(language)).toList();
    }
  }

  /**
   * {@snippet
   *  lang="properties" file="catalogue/the-versions-of-an-act.feature" region="today-is-the-day-in-brussels"
   * }
   */
  record TodayIsTheDayInBrussels(Instant now) implements Rule<LocalDate> {
    private static final ZoneId BRUSSELS = ZoneId.of("Europe/Brussels");

    @Override
    public LocalDate answer() {
      return LocalDate.ofInstant(now, BRUSSELS);
    }
  }
}
