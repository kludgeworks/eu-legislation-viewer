// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.net.URI;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * An act by its CELEX number, as Cellar has it. The number can identify, for example:
 *
 * <ul>
 *   <li>an act, {@code 32015R1998}
 *   <li>a corrigendum, {@code 32015R1998R(01)}
 *   <li>a document of the OJ C series, {@code C2017/413/12} or {@code C/2025/03118}.
 * </ul>
 *
 * <p>The Publications Office assigns the numbers, and their forms change. Thus only a value that
 * cannot be a CELEX number of an act is refused:
 *
 * <ul>
 *   <li>an empty value
 *   <li>a value with whitespace
 *   <li>a value in sector 0. This is the number of a consolidated version, for example {@code
 *       02015R1998-20260322}. It identifies a version, not an act.
 * </ul>
 *
 * <p>Cellar says whether an act has the number.
 */
@ValueObject
public record ActIdentifier(String celex) {
  private static final Pattern CELEX = Pattern.compile("[^0\\s]\\S*");

  /**
   * Matches a numbered act of secondary law, in sector 3. It captures the year, the type and the
   * number of the act. For example, {@code 32015R1998}.
   */
  private static final Pattern NUMBERED = Pattern.compile("3(\\d{4})([A-Z])0*(\\d+)");

  /**
   * The year from which EU acts share one numbering. The first acts of 2015 have it, for example
   * Delegated Regulation (EU) 2015/1.
   */
  private static final int YEAR_FIRST = 2015;

  /** Matches the CELEX number of a regulation, a directive or a decision, in sector 3. */
  private static final Pattern COVERED = Pattern.compile("3\\d{4}[RLD]\\d{4}(?:\\(\\d{2}\\))?");

  /**
   * Matches the CELEX of a corrigendum. This is the CELEX of the act, then R and the number of the
   * corrigendum in parentheses. For example, 32019R0103R(01).
   */
  private static final Pattern CORRIGENDUM = Pattern.compile("(.+)R\\((\\d+)\\)");

  public ActIdentifier {
    if (!isCelex(celex)) {
      throw new IllegalArgumentException("Not an act's CELEX number: " + celex);
    }
  }

  /**
   * Returns the year, the type and the number that the CELEX number of a numbered act of secondary
   * law gives, in sector 3. For example, 1998, R and 2531 for {@code 31998R2531}. Returns empty for
   * any other CELEX number, such as a corrigendum or a document of the C series. How the Official
   * Journal writes the number is {@link Search#theNumberAsWritten}.
   */
  public Optional<Numbered> numbered() {
    var matched = NUMBERED.matcher(celex);
    return matched.matches()
        ? Optional.of(
            new Numbered(
                Integer.parseInt(matched.group(1)),
                matched.group(2).charAt(0),
                Integer.parseInt(matched.group(3))))
        : Optional.empty();
  }

  /**
   * The year, the type and the number of a numbered act, as its CELEX number gives them.
   *
   * @param year the year of the number, for example 1998
   * @param type the letter of the type: R for a regulation, L for a directive, D for a decision
   * @param number the number, without zeros before it, for example 2531
   */
  @ValueObject
  public record Numbered(int year, char type, int number) {}

  /**
   * Returns whether this is the CELEX number of an act of a type that the viewer covers: a
   * regulation, a directive or a decision, in sector 3. For example, {@code 32015R1998} or {@code
   * 32022D0728(01)}. A judgment, {@code 62014CJ0362}, or a proposal, {@code 52020PC0825}, is not.
   */
  public boolean covered() {
    return COVERED.matcher(celex).matches();
  }

  /**
   * Returns whether the act's number alone says which act it is. This is true from 2015, when EU
   * acts started to share one numbering, and for anything that is not a numbered act.
   */
  public boolean numberedAlone() {
    var matched = NUMBERED.matcher(celex);
    return !matched.matches() || Integer.parseInt(matched.group(1)) >= YEAR_FIRST;
  }

  /** Returns the written number when the search rule gives one, else the CELEX year and number. */
  public Optional<String> number() {
    return Search.theNumberAsWritten(this, "")
        .map(WrittenNumber::number)
        .or(() ->
            numbered()
                .map(each -> String.format(Locale.ROOT, "%04d/%d", each.year(), each.number())));
  }

  /**
   * Returns how the Official Journal cites the act:
   *
   * <ul>
   *   <li>A numbered act is cited by its number ({@link #number}), without its title. For example,
   *       2017/815.
   *   <li>A corrigendum is cited by its number and the act. For example, "Corrigendum 1 to
   *       2019/103".
   *   <li>Anything else is cited by its CELEX.
   * </ul>
   */
  public String cited() {
    var corrigendum = CORRIGENDUM.matcher(celex);
    if (corrigendum.matches()) {
      return "Corrigendum "
          + Integer.parseInt(corrigendum.group(2))
          + " to "
          + new ActIdentifier(corrigendum.group(1)).cited();
    }
    return number().orElse(celex);
  }

  /**
   * Returns the act that this corrigendum corrects, or empty if this is not a corrigendum. For
   * example, 32019R0103R(01) corrects 32019R0103.
   */
  public Optional<ActIdentifier> corrected() {
    var corrigendum = CORRIGENDUM.matcher(celex);
    return corrigendum.matches()
        ? Optional.of(new ActIdentifier(corrigendum.group(1)))
        : Optional.empty();
  }

  /**
   * Returns whether this is a directive: a numbered act of secondary law whose type in the CELEX
   * number is {@code L}. For example, 32013L0036.
   */
  public boolean directive() {
    var matched = NUMBERED.matcher(celex);
    return matched.matches() && matched.group(2).equals("L");
  }

  /**
   * Returns whether this is a corrigendum. A corrigendum corrects the text of an act. It does not
   * amend it. For example, 32019R0103R(01) is one.
   */
  public boolean corrigendum() {
    return CORRIGENDUM.matcher(celex).matches();
  }

  /**
   * Returns the address of the act on EUR-Lex, by its CELEX, in {@code language}. For example,
   * {@code https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:32015R1998}.
   */
  public URI eurLex(Language language) {
    return EurLex.byCelex(celex, language);
  }

  /** Whether {@code value} is an act's CELEX number. */
  public static boolean isCelex(String value) {
    return CELEX.matcher(value).matches();
  }

  @Override
  public String toString() {
    return celex;
  }
}
