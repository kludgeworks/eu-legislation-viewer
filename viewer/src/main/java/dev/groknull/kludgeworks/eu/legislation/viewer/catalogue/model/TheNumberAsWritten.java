// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.WrittenNumber;
import java.util.Locale;
import java.util.regex.Pattern;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.core.annotation.Order;

/**
 * The rule point "how the Official Journal writes the number of an act". The facts are the year,
 * the type and the number that the CELEX number of a regulation, a directive or a decision gives,
 * and the English title of the act. The answer is the number as written. {@link Citations} asks it.
 */
@Kludgement(group = RuleGroup.SEARCH, name = "the-number-as-written")
public interface TheNumberAsWritten extends Rule<TheNumberAsWritten.Facts, WrittenNumber> {

  /**
   * The facts of the number of one act.
   *
   * @param numbered the year, the type and the number of the act, from its CELEX number
   * @param title its English title, as the Official Journal gives it. Empty if there is none.
   */
  @ValueObject
  record Facts(ActIdentifier.Numbered numbered, String title) {}

  /**
   * Returns whether the Official Journal writes the year of {@code numbered} with four digits. It
   * does from 1999.
   */
  private static boolean fourDigits(ActIdentifier.Numbered numbered) {
    return numbered.year() >= 1999;
  }

  /**
   * Returns whether {@code numbered} is in the one numbering of EU acts, the year first, then the
   * number. It is from 2015.
   */
  private static boolean oneNumbering(ActIdentifier.Numbered numbered) {
    return numbered.year() >= 2015;
  }

  /** Returns the year of {@code numbered} with the digits of the Official Journal. */
  private static String year(ActIdentifier.Numbered numbered) {
    return !fourDigits(numbered)
        ? String.format(Locale.ROOT, "%02d", numbered.year() % 100)
        : String.valueOf(numbered.year());
  }

  /** Returns "No", the number, then the year. */
  private static WrittenNumber numberFirst(ActIdentifier.Numbered numbered) {
    return new WrittenNumber(true, numbered.number() + "/" + year(numbered));
  }

  /** Returns the year, then the number. */
  private static WrittenNumber yearFirst(ActIdentifier.Numbered numbered) {
    return new WrittenNumber(false, year(numbered) + "/" + numbered.number());
  }

  /**
   * A decision until 2014 can have "Decision No" before its number in the title. This decision uses
   * the form for a regulation of the same year.
   */
  @Order(10)
  final class DecisionNoInTheTitle implements TheNumberAsWritten {
    /** The spaces between the words of a title. A title of Cellar can have a no-break space. */
    private static final Pattern SPACES = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    @Override
    public boolean supports(Facts facts) {
      var numbered = facts.numbered();
      return numbered.type() == 'D'
          && !oneNumbering(numbered)
          && SPACES
              .matcher(facts.title())
              .replaceAll(" ")
              .contains("Decision No " + numberFirst(numbered).number());
    }

    @Override
    public WrittenNumber answer(Facts facts) {
      return numberFirst(facts.numbered());
    }
  }

  /** An act of 2015 or later: the year of four digits, then the number. */
  @Order(20)
  final class From2015 implements TheNumberAsWritten {
    @Override
    public boolean supports(Facts facts) {
      return oneNumbering(facts.numbered());
    }

    @Override
    public WrittenNumber answer(Facts facts) {
      return yearFirst(facts.numbered());
    }
  }

  /** A regulation from 1999 to 2014: "No", the number, then the year of four digits. */
  @Order(30)
  final class RegulationFrom1999 implements TheNumberAsWritten {
    @Override
    public boolean supports(Facts facts) {
      var numbered = facts.numbered();
      return numbered.type() == 'R' && fourDigits(numbered) && !oneNumbering(numbered);
    }

    @Override
    public WrittenNumber answer(Facts facts) {
      return numberFirst(facts.numbered());
    }
  }

  /** A regulation until 1998: "No", the number, then the year of two digits. */
  @Order(40)
  final class RegulationUntil1998 implements TheNumberAsWritten {
    @Override
    public boolean supports(Facts facts) {
      var numbered = facts.numbered();
      return numbered.type() == 'R' && !fourDigits(numbered);
    }

    @Override
    public WrittenNumber answer(Facts facts) {
      return numberFirst(facts.numbered());
    }
  }

  /** A directive or a decision from 1999 to 2014: the year of four digits, then the number. */
  @Order(50)
  final class DirectiveOrDecisionFrom1999 implements TheNumberAsWritten {
    @Override
    public boolean supports(Facts facts) {
      var numbered = facts.numbered();
      return numbered.type() != 'R' && fourDigits(numbered) && !oneNumbering(numbered);
    }

    @Override
    public WrittenNumber answer(Facts facts) {
      return yearFirst(facts.numbered());
    }
  }

  /** A directive or a decision until 1998: the year of two digits, then the number. */
  @Order(60)
  final class DirectiveOrDecisionUntil1998 implements TheNumberAsWritten {
    @Override
    public WrittenNumber answer(Facts facts) {
      return yearFirst(facts.numbered());
    }
  }
}
