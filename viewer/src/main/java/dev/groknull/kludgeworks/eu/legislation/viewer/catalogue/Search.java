// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.rules.BusinessRule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Pattern;

/**
 * The feature "Search": one function for each of its rules. A rule reads facts and gives one new
 * fact. It does not call another rule: the search of the catalogue ({@link Searches#numbered})
 * applies the rules, and gives the result of one rule to the next.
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
   *   <li>An act from 2015: the year of four digits, then the number. For example, "(EU)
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
  @BusinessRule(group = RuleGroup.SEARCH, name = "the-number-as-written")
  public static Optional<WrittenNumber> theNumberAsWritten(ActIdentifier act, String title) {
    return act.numbered()
        .filter(numbered -> "RLD".indexOf(numbered.type()) >= 0)
        .map(numbered -> {
          var year =
              numbered.year() < FOUR_DIGITS
                  ? "%02d".formatted(numbered.year() % 100)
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

  /**
   * A citation goes to an act only if it names one act. The acts that a citation can name are the
   * acts whose year and number are its two numbers, in either order. Of these acts, the citation
   * names only the acts of its kind and its subtype, if the reader typed them. If some of them have
   * the number as the reader typed it, the citation names only these acts. To be as written, the
   * act must also have "No", the designation and the suffix that the reader typed.
   *
   * <p>For example, "2015/98" names Regulation (EC) No 2015/98 and Delegated Regulation (EU)
   * 2015/98: the reader gets the list of the two. "2531/1998" names Regulation (EC) No 2531/98,
   * because no act has the number as written.
   *
   * @param citation the citation that the reader typed
   * @param candidates the acts whose year and number are the two numbers of the citation
   * @return the acts that the citation names, in the order of {@code candidates}. One act: the
   *     search goes to it. More: the reader gets their list.
   */
  @BusinessRule(group = RuleGroup.SEARCH, name = "a-citation-goes-to-one-act", revision = 2)
  public static List<ActIdentifier> aCitationGoesToOneAct(
      Citation citation, List<Citation.Candidate> candidates) {
    var ofItsType =
        candidates.stream()
            .filter(each ->
                citation.kind().isEmpty()
                    || each.act().celex().substring(5, 6).equals(citation.kind()))
            .filter(each ->
                citation.subtype().isEmpty()
                    || each.type() != null && each.type().code().endsWith("_" + citation.subtype()))
            .toList();
    var asWritten =
        ofItsType.stream()
            .filter(each -> {
              var written = each.written();
              if (written == null || !written.number().equals(citation.numbers())) {
                return false;
              }
              var title = SPACES.matcher(each.title()).replaceAll("").toUpperCase(Locale.ROOT);
              return (!citation.no() || written.no())
                  && (citation.designation().isEmpty()
                      || title.contains("(" + citation.designation() + ")"))
                  && (citation.suffix().isEmpty()
                      || title.contains(written.number() + "/" + citation.suffix()));
            })
            .toList();
    return (asWritten.isEmpty() ? ofItsType : asWritten)
        .stream().map(Citation.Candidate::act).distinct().toList();
  }

  /**
   * A number in a citation can be the year of the act. A number of four digits is the year. A
   * number of two digits is a year from 1900 to 1999, as the Official Journal wrote the years until
   * 1998. A number of one or three digits is no year.
   *
   * @param typed the number, as the reader typed it
   * @return the year that the number can be. Empty if it can be no year.
   */
  @BusinessRule(group = RuleGroup.SEARCH, name = "a-year-of-two-digits", revision = 2)
  public static OptionalInt aYearOfTwoDigits(String typed) {
    return switch (typed.length()) {
      case 4 -> OptionalInt.of(Integer.parseInt(typed));
      case 2 -> OptionalInt.of(1900 + Integer.parseInt(typed));
      default -> OptionalInt.empty();
    };
  }
}
