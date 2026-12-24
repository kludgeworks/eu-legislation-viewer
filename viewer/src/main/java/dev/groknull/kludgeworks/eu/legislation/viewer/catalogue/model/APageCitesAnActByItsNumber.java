// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.Order;

/**
 * The rule point "how a page cites an act". The answer is the citation, in the first form that
 * applies. {@link Citations} asks it.
 */
@Kludgement(group = RuleGroup.SEARCH, name = "a-page-cites-an-act-by-its-number")
public interface APageCitesAnActByItsNumber extends Rule<APageCitesAnActByItsNumber.Facts, String> {

  /**
   * The facts of the citation of one act.
   *
   * @param act the act
   * @param number its number without "No": as written, else the year and the number of its CELEX
   *     number. Null if its CELEX number gives no number.
   * @param title its English title, as the Official Journal gives it. Empty if there is none.
   * @param corrected how a page cites the act that it corrects. Null if it is not a corrigendum.
   */
  @ValueObject
  record Facts(
      ActIdentifier act, @Nullable String number, String title, @Nullable String corrected) {}

  /**
   * A corrigendum: "Corrigendum", its number, "to", and the citation of the act that it corrects.
   */
  @Order(10)
  final class ACorrigendum implements APageCitesAnActByItsNumber {
    @Override
    public boolean supports(Facts facts) {
      return facts.corrected() != null;
    }

    @Override
    public String answer(Facts facts) {
      return "Corrigendum "
          + facts.act().corrigendumNumber().orElseThrow()
          + " to "
          + facts.corrected();
    }
  }

  /**
   * A regulation before 2015 whose English title gives "Regulation", the words in brackets, "No"
   * and its number: "Reg.", the words in brackets, and its number. Cellar's titles can have a
   * no-break space after "No".
   */
  @Order(20)
  final class ARegulationBefore2015 implements APageCitesAnActByItsNumber {
    @Override
    public boolean supports(Facts facts) {
      return found(facts).isPresent();
    }

    @Override
    public String answer(Facts facts) {
      var found = found(facts).orElseThrow();
      return "Reg. (" + found.group(1) + ") " + facts.number();
    }

    /** Returns the number in the title, or empty if the title does not give it so. */
    private static Optional<Matcher> found(Facts facts) {
      return before2015(facts)
          .map(number ->
              Pattern.compile(
                      "Regulation\\s+\\(([^)]+)\\)\\s+No\\s+" + Pattern.quote(number) + "\\b",
                      Pattern.UNICODE_CHARACTER_CLASS)
                  .matcher(facts.title()))
          .filter(Matcher::find);
    }
  }

  /**
   * A directive or a decision before 2015 whose English title gives "Directive" or "Decision", its
   * number and the letters after the number: "Dir." or "Dec.", its number, and those letters.
   */
  @Order(30)
  final class ADirectiveOrADecisionBefore2015 implements APageCitesAnActByItsNumber {
    @Override
    public boolean supports(Facts facts) {
      return found(facts).isPresent();
    }

    @Override
    public String answer(Facts facts) {
      var found = found(facts).orElseThrow();
      return (found.group(1).equals("Directive") ? "Dir. " : "Dec. ")
          + facts.number()
          + "/"
          + found.group(2);
    }

    /** Returns the number in the title, or empty if the title does not give it so. */
    private static Optional<Matcher> found(Facts facts) {
      return before2015(facts)
          .map(number ->
              Pattern.compile(
                      "(Directive|Decision)\\s+(?:No\\s+)?"
                          + Pattern.quote(number)
                          + "/([A-Za-z]+(?:,\\s?[A-Za-z]+)?)",
                      Pattern.UNICODE_CHARACTER_CLASS)
                  .matcher(facts.title()))
          .filter(Matcher::find);
    }
  }

  /** All other acts: the number, else the CELEX number. */
  @Order(40)
  final class AnotherAct implements APageCitesAnActByItsNumber {
    @Override
    public String answer(Facts facts) {
      return Objects.requireNonNullElse(facts.number(), facts.act().celex());
    }
  }

  /**
   * Returns the number of an act that its number alone does not name, or empty. From 2015, EU acts
   * share one numbering.
   */
  private static Optional<String> before2015(Facts facts) {
    return facts.act().numberedAlone() ? Optional.empty() : Optional.ofNullable(facts.number());
  }
}
