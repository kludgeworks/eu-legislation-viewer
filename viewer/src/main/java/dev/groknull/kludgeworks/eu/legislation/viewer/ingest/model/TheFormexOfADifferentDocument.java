// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.jspecify.annotations.Nullable;

/**
 * The CELEX number of a consolidated version starts with 0 and ends with the date.
 *
 * <p>The answer is whether the Formex is that of a different document.
 *
 * {@snippet
 *  lang="properties" file="ingest/the-text-of-a-version.feature" region="the-formex-of-a-different-document"
 * }
 *
 * @param filedUnder the CELEX number that Cellar files the Formex with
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
