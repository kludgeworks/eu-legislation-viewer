// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import io.cucumber.java.DataTableType;
import io.cucumber.java.ParameterType;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * The words of the content module's rules, as plain values: the parameter types of the steps
 * ({@code {place}}, {@code {act}}, {@code {day}}), and the rows of the tables that the features
 * give. A tag names an act by its CELEX number, and the steps find a place by its words, so an act
 * and a place are text here. The catalogue has types for them, but the content module does not use
 * the catalogue.
 */
public class ContentTypes {
  private static final DateTimeFormatter DAY =
      DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.UK);

  /**
   * An act, as the rules cite it. The year is first in a directive, in a decision and in a
   * regulation from 2015, and the number is first in an older regulation.
   */
  private static final Pattern CITED =
      Pattern.compile("(Directive |Decision )?(\\d{1,4})/(\\d{1,4})");

  /**
   * A place, as the pages name it. For example, "point 8.1.2.3 point (c)". It does not start with
   * "the", so that "the neighbour point 1.2.2.3 point (a)" is not a place.
   */
  @ParameterType("(?!the ).+")
  public String place(String words) {
    return words;
  }

  /** A day, as the pages write it. For example, "1 October 2026". */
  @ParameterType("\\d{1,2} [A-Z][a-z]+ \\d{4}")
  public LocalDate day(String day) {
    return LocalDate.parse(day, DAY);
  }

  /**
   * The CELEX number of an act, as the rules cite it: "2015/1998" or "Directive 2013/36". The class
   * {@code catalogue.Cited} has the full rule, but the content module does not use the catalogue.
   */
  @ParameterType("\\d{1,4}/\\d{1,4}|Directive \\d{4}/\\d+|Decision \\d{4}/\\d+")
  public String act(String cited) {
    var matcher = CITED.matcher(cited);
    if (!matcher.matches()) {
      throw new IllegalArgumentException("Not an act as the rules cite one: " + cited);
    }
    var kind = matcher.group(1) == null ? "R" : matcher.group(1).equals("Decision ") ? "D" : "L";
    var first = Integer.parseInt(matcher.group(2));
    var second = Integer.parseInt(matcher.group(3));
    var yearFirst = !kind.equals("R") || first >= 2015;
    return String.format(
        Locale.ROOT, "3%d%s%04d", yearFirst ? first : second, kind, yearFirst ? second : first);
  }

  /**
   * A tag as a table gives it: its act, its modification, and the place that it was taken from, if
   * the occurrence has no tag of its own. The place is found in the text of the scenario.
   */
  public record TagRow(String act, Modification modification, @Nullable String takenFromPlace) {}

  @DataTableType
  public TagRow tag(Map<String, String> row) {
    var from = row.get("taken from");
    return new TagRow(act(cell(row, "act")), Modification.of(cell(row, "modification")), from);
  }

  private static String cell(Map<String, String> row, String column) {
    return Objects.requireNonNull(row.get(column), column);
  }
}
