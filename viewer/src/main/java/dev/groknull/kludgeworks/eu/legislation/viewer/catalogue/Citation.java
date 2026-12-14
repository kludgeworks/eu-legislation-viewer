// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The citation of an act that a reader types in the search: two numbers with a slash between them,
 * and the words around them that the reader typed. For example, "Regulation (EC) No 2531/98",
 * "679/2016" or "Directive 95/46/EC". The acts that it names are {@link
 * Search#aCitationGoesToOneAct}.
 *
 * @param first the number before the slash, with its digits as the reader typed them
 * @param second the number after the slash, with its digits as the reader typed them
 * @param kind the kind of act that it names, as the letter of its CELEX: R for a regulation, L for
 *     a directive, D for a decision. Empty if it names no kind.
 * @param subtype IMPL for an implementing act, DEL for a delegated act. Empty if it names neither.
 * @param no whether the reader typed "No" before the numbers
 * @param designation the letters in parentheses before the numbers, in upper case: EU, EC, EEC,
 *     EURATOM or ECSC. Empty if the reader typed none.
 * @param suffix the letters after the numbers, in upper case: for example EC or CFSP in
 *     "2010/185/CFSP". Empty if the reader typed none.
 */
@ValueObject
public record Citation(
    String first,
    String second,
    String kind,
    String subtype,
    boolean no,
    String designation,
    String suffix) {

  private static final Pattern CITATION =
      Pattern.compile(
          "(?:(?:(implementing|delegated)\\s+)?(regulation|directive|decision)\\s+)?"
              + "(?:\\(\\s*(eu|ec|eec|euratom|ecsc)\\s*\\)\\s*)?"
              + "(?:(no)\\.?\\s*)?"
              + "(\\d{1,4})\\s*/\\s*(\\d{1,4})"
              + "(?:\\s*/\\s*(eu|ec|eec|cfsp|jha|euratom|ecsc))?",
          Pattern.CASE_INSENSITIVE);

  /** Returns the citation that {@code typed} is, or empty if it is none. */
  public static Optional<Citation> read(String typed) {
    var citation = CITATION.matcher(typed.strip());
    if (!citation.matches()) {
      return Optional.empty();
    }
    var kind =
        switch (lower(citation.group(2))) {
          case "regulation" -> "R";
          case "directive" -> "L";
          case "decision" -> "D";
          default -> "";
        };
    var subtype =
        switch (lower(citation.group(1))) {
          case "implementing" -> "IMPL";
          case "delegated" -> "DEL";
          default -> "";
        };
    return Optional.of(
        new Citation(
            citation.group(5),
            citation.group(6),
            kind,
            subtype,
            citation.group(4) != null,
            upper(citation.group(3)),
            upper(citation.group(7))));
  }

  /** Returns the two numbers as the reader typed them, with the slash: for example, 2531/98. */
  public String numbers() {
    return first + "/" + second;
  }

  private static String lower(@Nullable String group) {
    return Objects.toString(group, "").toLowerCase(Locale.ROOT);
  }

  private static String upper(@Nullable String group) {
    return Objects.toString(group, "").toUpperCase(Locale.ROOT);
  }

  /**
   * An act that a citation can name: one whose year and number are its two numbers, in the one
   * order or the other.
   *
   * @param act the act
   * @param type its resource type, for example REG_IMPL. Null if the catalogue has none.
   * @param title its English title, as the Official Journal gives it. Empty if the catalogue has
   *     none.
   * @param written its number as the Official Journal writes it ({@link
   *     Search#theNumberAsWritten}). Null for an act whose number the rule does not give.
   */
  @ValueObject
  public record Candidate(
      ActIdentifier act,
      @Nullable ResourceType type,
      String title,
      @Nullable WrittenNumber written) {}
}
