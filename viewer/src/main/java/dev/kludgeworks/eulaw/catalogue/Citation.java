// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The citation of an act that a reader types in the search: two numbers with a slash between them,
 * and the words around them that the reader typed. For example, "Regulation (EC) No 2531/98",
 * "679/2016" or "Directive 95/46/EC". The acts that it names are {@code Citations.named}.
 *
 * @param first the number before the slash, with its digits as the reader typed them
 * @param second the number after the slash, with its digits as the reader typed them
 * @param kind the kind of act that it names. Null if it names no kind.
 * @param subtype whether it names an implementing or a delegated act. Null if it names neither.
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
    @Nullable CelexType kind,
    @Nullable Subtype subtype,
    boolean no,
    String designation,
    String suffix) {

  /** What a delegated or an implementing act has at the end of its {@link ResourceType}. */
  public enum Subtype {
    /** An implementing act. */
    IMPL,
    /** A delegated act. */
    DEL
  }

  private static final String REGULATION = "regulation";
  private static final String DIRECTIVE = "directive";
  private static final String DECISION = "decision";
  private static final String IMPLEMENTING = "implementing";
  private static final String DELEGATED = "delegated";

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
    return Optional.of(
        new Citation(
            citation.group(5),
            citation.group(6),
            kind(citation.group(2)),
            subtype(citation.group(1)),
            citation.group(4) != null,
            upper(citation.group(3)),
            upper(citation.group(7))));
  }

  private static @Nullable CelexType kind(@Nullable String word) {
    return switch (lower(word)) {
      case REGULATION -> CelexType.REGULATION;
      case DIRECTIVE -> CelexType.DIRECTIVE;
      case DECISION -> CelexType.DECISION;
      default -> null;
    };
  }

  private static @Nullable Subtype subtype(@Nullable String word) {
    return switch (lower(word)) {
      case IMPLEMENTING -> Subtype.IMPL;
      case DELEGATED -> Subtype.DEL;
      default -> null;
    };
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
   * @param written its number as the Official Journal writes it ({@code TheNumberAsWritten}). Null
   *     for an act whose number the rule does not give.
   */
  @ValueObject
  public record Candidate(
      ActIdentifier act,
      @Nullable ResourceType type,
      String title,
      @Nullable WrittenNumber written) {}
}
