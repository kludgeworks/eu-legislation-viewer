// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.WrittenNumber;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * How the Official Journal writes the number of an act. The facts are the year, the type and the
 * number that the CELEX number of a regulation, a directive or a decision gives, and the English
 * title of the act. The answer is the number as written.
 *
 * {@snippet lang="properties" file="catalogue/search.feature" region="the-number-as-written"}
 *
 * @param numbered the year, the type and the number of the act, from its CELEX number
 * @param title its English title, as the Official Journal gives it. Empty if there is none.
 */
public record TheNumberAsWritten(ActIdentifier.Numbered numbered, String title)
    implements Rule<WrittenNumber> {

  /** The spaces between the words of a title. A title of Cellar can have a no-break space. */
  private static final Pattern SPACES = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

  @Override
  public WrittenNumber answer() {
    if (numbered.type() == 'D'
        && !oneNumbering()
        && SPACES
            .matcher(title)
            .replaceAll(" ")
            .contains("Decision No " + numberFirst().number())) {
      return numberFirst();
    }
    if (oneNumbering()) {
      return yearFirst();
    }
    if (numbered.type() == 'R' && fourDigits() && !oneNumbering()) {
      return numberFirst();
    }
    if (numbered.type() == 'R' && !fourDigits()) {
      return numberFirst();
    }
    if (numbered.type() != 'R' && fourDigits() && !oneNumbering()) {
      return yearFirst();
    }
    return yearFirst();
  }

  /** Returns whether the Official Journal writes the year with four digits. It does from 1999. */
  private boolean fourDigits() {
    return numbered.year() >= 1999;
  }

  /**
   * Returns whether the act is in the one numbering of EU acts, the year first, then the number. It
   * is from 2015.
   */
  private boolean oneNumbering() {
    return numbered.year() >= 2015;
  }

  /** Returns the year with the digits of the Official Journal. */
  private String year() {
    return !fourDigits()
        ? String.format(Locale.ROOT, "%02d", numbered.year() % 100)
        : String.valueOf(numbered.year());
  }

  private WrittenNumber numberFirst() {
    return new WrittenNumber(true, numbered.number() + "/" + year());
  }

  private WrittenNumber yearFirst() {
    return new WrittenNumber(false, year() + "/" + numbered.number());
  }
}
