// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * The title of an act after its date, as a page shows it under the number of the act.
 *
 * @param text the title, or null if the data has none
 * @param language the ISO code of its language, or null without a title
 */
record Subject(@Nullable String text, @Nullable String language) {
  /**
   * Finds where the date in a title ends. Group 1 is the title up to its date, for example "…
   * 2015/1998 of 5 November 2015". Group 2 is the rest of the title. The spaces can be any
   * horizontal space ({@code \\h}), because the titles in Cellar have no-break spaces in dates. For
   * example, 18&nbsp;June 2012.
   */
  static final Pattern DATED =
      Pattern.compile("(.+?\\hof\\h\\d{1,2}\\h\\p{Lu}\\p{Ll}+\\h\\d{4})\\h+(.+)");

  /**
   * Returns the subject of {@code each}, in {@code language} if the data has its title in it, else
   * in English.
   */
  static Subject of(Act act, ActIdentifier each, Language language) {
    return of(History.Reference.of(act, each, language).title());
  }

  /**
   * Returns the subject from {@code title}. An English title is cut after its date. For example,
   * "amending Regulation (EU) 2018/1862 as regards the entry of information alerts".
   */
  static Subject of(History.@Nullable Title title) {
    if (title == null) {
      return new Subject(null, null);
    }
    var dated = DATED.matcher(title.text());
    return new Subject(
        title.language() == Language.ENG && dated.matches() ? dated.group(2) : title.text(),
        title.language().iso());
  }
}
