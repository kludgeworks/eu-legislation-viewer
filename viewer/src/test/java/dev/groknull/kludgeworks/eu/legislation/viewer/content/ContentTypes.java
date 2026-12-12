// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Cited;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import io.cucumber.java.DataTableType;
import io.cucumber.java.ParameterType;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * The words of the content module's rules, as the domain's types: the parameter types of the steps
 * ({@code {place}}, {@code {act}}, {@code {day}}), and the rows of the tables that the features
 * give. An act is cited as the other rules cite it ({@link Cited}).
 */
public class ContentTypes {
  private static final DateTimeFormatter DAY =
      DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.UK);

  /**
   * A place, as the pages name it. For example, "point 8.1.2.3 point (c)". It does not start with
   * "the", so that "the neighbour point 1.2.2.3 point (a)" is not a place.
   */
  @ParameterType("(?!the ).+")
  public Place place(String words) {
    return new Place(words);
  }

  /** A day, as the pages write it. For example, "1 October 2026". */
  @ParameterType("\\d{1,2} [A-Z][a-z]+ \\d{4}")
  public LocalDate day(String day) {
    return LocalDate.parse(day, DAY);
  }

  /** An act, as the rules cite it: "2015/1998" or "Directive 2013/36". */
  @ParameterType("\\d{1,4}/\\d{1,4}|Directive \\d{4}/\\d+|Decision \\d{4}/\\d+")
  public ActIdentifier act(String cited) {
    return Cited.act(cited);
  }

  /**
   * A tag as a table gives it: its act, its modification, and the place that it was taken from, if
   * the occurrence has no tag of its own. The place is found in the text of the scenario.
   */
  public record TagRow(ActIdentifier act, Modification modification, @Nullable Place takenFrom) {}

  @DataTableType
  public TagRow tag(Map<String, String> row) {
    var from = row.get("taken from");
    return new TagRow(
        Cited.act(cell(row, "act")),
        Modification.of(cell(row, "modification")),
        from == null ? null : new Place(from));
  }

  private static String cell(Map<String, String> row, String column) {
    return Objects.requireNonNull(row.get(column), column);
  }
}
