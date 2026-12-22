// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The feature "Search": the rule "the number as written". The other rules of the feature are
 * classes that {@link Citations} asks: {@link AYearOfTwoDigits} and {@link ACitationGoesToOneAct}.
 */
public final class Search {

  /** The first year whose numbers the Official Journal writes with a year of four digits. */
  private static final int FOUR_DIGITS = 1999;

  /** The first year of the one numbering of EU acts: the year first, then the number. */
  private static final int ONE_NUMBERING = 2015;

  /** The spaces between the words of a title. A title of Cellar can have a no-break space. */
  private static final Pattern SPACES = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

  private Search() {}

  /**
   * How the Official Journal writes the number of an act. The CELEX number gives the year and the
   * number. The order, the digits of the year and "No" change with the type of act and the year:
   *
   * <ul>
   *   <li>An act of 2015 or later: the year of four digits, then the number. For example, "(EU)
   *       2015/1998".
   *   <li>A regulation from 1999 to 2014: "No", the number, then the year of four digits. For
   *       example, "No 185/2010".
   *   <li>A regulation until 1998: "No", the number, then the year of two digits. For example, "No
   *       2531/98".
   *   <li>A directive or a decision from 1999 to 2014: the year of four digits, then the number.
   *       For example, "2010/185/CFSP".
   *   <li>A directive or a decision until 1998: the year of two digits, then the number. For
   *       example, "95/46/EC".
   *   <li>A decision until 2014 whose title has "Decision No" before its number: as a regulation of
   *       its year. For example, "Decision No 1082/2013/EU".
   * </ul>
   *
   * @param act the act
   * @param title its English title, as the Official Journal gives it. Empty if there is none.
   * @return its number as written. Empty for an act that is not a regulation, a directive or a
   *     decision of sector 3.
   */
  @Kludgement(group = RuleGroup.SEARCH, name = "the-number-as-written")
  public static Optional<WrittenNumber> theNumberAsWritten(ActIdentifier act, String title) {
    return act.numbered()
        .filter(numbered -> "RLD".indexOf(numbered.type()) >= 0)
        .map(numbered -> {
          var year =
              numbered.year() < FOUR_DIGITS
                  ? String.format(Locale.ROOT, "%02d", numbered.year() % 100)
                  : String.valueOf(numbered.year());
          var decisionNo =
              numbered.type() == 'D'
                  && SPACES
                      .matcher(title)
                      .replaceAll(" ")
                      .contains("Decision No " + numbered.number() + "/" + year);
          var numberFirst =
              numbered.year() < ONE_NUMBERING && (numbered.type() == 'R' || decisionNo);
          return new WrittenNumber(
              numberFirst,
              numberFirst ? numbered.number() + "/" + year : year + "/" + numbered.number());
        });
  }
}
