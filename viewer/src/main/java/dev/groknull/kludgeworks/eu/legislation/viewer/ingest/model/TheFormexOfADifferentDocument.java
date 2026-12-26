// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.jspecify.annotations.Nullable;

/**
 * Sometimes Cellar files the Formex of one document with the CELEX number of a different document.
 * The viewer refuses the Formex in these cases. It is a consolidated text, and the date on which it
 * starts is not the date in the CELEX number. Or it is the Formex of a document of a different
 * type: one is a consolidated text, and the other is a document of the Official Journal. The CELEX
 * number of a consolidated version starts with 0 and ends with the date, for example
 * 02013D0255-20160529.
 *
 * <p>The answer is whether the Formex is that of a different document.
 *
 * @param filedUnder the CELEX number that Cellar files the Formex with
 * @param consolidated whether the Formex is a consolidated text
 * @param starts the date on which the consolidated text starts. Null if the Formex is not a
 *     consolidated text.
 */
public record TheFormexOfADifferentDocument(
    String filedUnder, boolean consolidated, @Nullable LocalDate starts) implements Rule<Boolean> {

  @Override
  public Boolean answer() {
    if (filedUnder.startsWith("0") != consolidated) {
      return true;
    }
    return consolidated
        && (starts == null
            || !filedUnder.endsWith("-" + starts.format(DateTimeFormatter.BASIC_ISO_DATE)));
  }
}
