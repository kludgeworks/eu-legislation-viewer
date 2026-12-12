// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model;

import dev.groknull.kludgeworks.eu.legislation.rules.BusinessRule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.jspecify.annotations.Nullable;

/**
 * The feature "The text of a version": one function for each of its rules. A rule reads facts and
 * gives one new fact. It does not call another rule.
 */
public final class TheTextOfAVersion {

  private TheTextOfAVersion() {}

  /**
   * Sometimes Cellar files the Formex of one document with the CELEX number of a different
   * document. The viewer refuses the Formex in these cases. It is a consolidated text, and the date
   * on which it starts is not the date in the CELEX number. Or it is a consolidated text with the
   * CELEX number of a document of the Official Journal. Or it is a document of the Official Journal
   * with the CELEX number of a consolidated version. The CELEX number of a consolidated version
   * starts with 0 and ends with the date, for example 02013D0255-20160529.
   *
   * @param filedUnder the CELEX number that Cellar files the Formex with
   * @param consolidated whether the Formex is a consolidated text
   * @param starts the date on which the consolidated text starts. Null if the Formex is not a
   *     consolidated text.
   * @return whether the Formex is that of a different document
   */
  @BusinessRule(
      group = RuleGroup.THE_TEXT_OF_A_VERSION,
      name = "the-formex-of-a-different-document",
      revision = 2)
  public static boolean theFormexOfADifferentDocument(
      String filedUnder, boolean consolidated, @Nullable LocalDate starts) {
    if (filedUnder.startsWith("0") != consolidated) {
      return true;
    }
    return consolidated
        && (starts == null
            || !filedUnder.endsWith("-" + starts.format(DateTimeFormatter.BASIC_ISO_DATE)));
  }
}
