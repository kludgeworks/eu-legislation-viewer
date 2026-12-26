// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * How a page cites an act. The answer is the citation, in the first form that applies. {@link
 * Citations} asks it.
 *
 * @param act the act
 * @param number its number without "No": as written, else the year and the number of its CELEX
 *     number. Null if its CELEX number gives no number.
 * @param title its English title, as the Official Journal gives it. Empty if there is none.
 * @param corrected how a page cites the act that it corrects. Null if it is not a corrigendum.
 */
public record APageCitesAnActByItsNumber(
    ActIdentifier act, @Nullable String number, String title, @Nullable String corrected)
    implements Rule<String> {

  @Override
  public String answer() {
    // A corrigendum: "Corrigendum", its number, "to", and the citation of the act that it corrects.
    if (corrected != null) {
      return "Corrigendum " + act.corrigendumNumber().orElseThrow() + " to " + corrected;
    }
    // A regulation before 2015 whose English title gives "Regulation", the words in brackets, "No"
    // and its number: "Reg.", the words in brackets, and its number. Cellar's titles can have a
    // no-break space after "No".
    var regulation = regulation();
    if (regulation.isPresent()) {
      return "Reg. (" + regulation.orElseThrow().group(1) + ") " + number;
    }
    // A directive or a decision before 2015 whose English title gives "Directive" or "Decision",
    // its number and the letters after the number: "Dir." or "Dec.", its number, and those letters.
    var directiveOrDecision = directiveOrDecision();
    if (directiveOrDecision.isPresent()) {
      var found = directiveOrDecision.orElseThrow();
      return (found.group(1).equals("Directive") ? "Dir. " : "Dec. ")
          + number
          + "/"
          + found.group(2);
    }
    // All other acts: the number, else the CELEX number.
    return Objects.requireNonNullElse(number, act.celex());
  }

  /** Returns the number in the title of a regulation, or empty if the title does not give it so. */
  private Optional<Matcher> regulation() {
    return before2015()
        .map(each ->
            Pattern.compile(
                    "Regulation\\s+\\(([^)]+)\\)\\s+No\\s+" + Pattern.quote(each) + "\\b",
                    Pattern.UNICODE_CHARACTER_CLASS)
                .matcher(title))
        .filter(Matcher::find);
  }

  /**
   * Returns the number in the title of a directive or a decision, or empty if the title does not
   * give it so.
   */
  private Optional<Matcher> directiveOrDecision() {
    return before2015()
        .map(each ->
            Pattern.compile(
                    "(Directive|Decision)\\s+(?:No\\s+)?"
                        + Pattern.quote(each)
                        + "/([A-Za-z]+(?:,\\s?[A-Za-z]+)?)",
                    Pattern.UNICODE_CHARACTER_CLASS)
                .matcher(title))
        .filter(Matcher::find);
  }

  /**
   * Returns the number of an act that its number alone does not name, or empty. From 2015, EU acts
   * share one numbering.
   */
  private Optional<String> before2015() {
    return act.numberedAlone() ? Optional.empty() : Optional.ofNullable(number);
  }
}
