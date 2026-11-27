// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import org.jspecify.annotations.Nullable;

/**
 * The title of an act after its date, as a page shows it under the number of the act.
 *
 * @param text the title, or null if the data has none
 * @param language the ISO code of its language, or null without a title
 */
record Subject(@Nullable String text, @Nullable String language) {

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
    var dated = Wording.DATED.matcher(title.text());
    return new Subject(
        title.language() == Language.ENG && dated.matches() ? dated.group(2) : title.text(),
        title.language().iso());
  }
}
