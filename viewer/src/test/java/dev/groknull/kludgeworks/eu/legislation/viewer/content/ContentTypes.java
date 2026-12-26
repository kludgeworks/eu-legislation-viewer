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
 * give. A tag names an act by its CELEX number, and an occurrence has an eId, so an act and a place
 * are text here. The catalogue has types for them, but the content module does not use the
 * catalogue.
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

  /** The eId of each place that the features name, in the text of its example. */
  private static final Map<String, String> PLACES =
      Map.ofEntries(
          Map.entry("point 1.2.2.3", "anx/pnt_1.2.2.3"),
          Map.entry("point 1.2.2.3 point (a)", "anx/pnt_1.2.2.3/pnt_a"),
          Map.entry("point 6.0.6", "anx/pnt_6.0.6"),
          Map.entry("point 6.0.6 point (a)", "anx/pnt_6.0.6/pnt_a"),
          Map.entry("point 6.1.3", "anx/pnt_6.1.3"),
          Map.entry("point 6.3.2.6 point (e)", "anx/pnt_6.3.2.6/pnt_e"),
          Map.entry("point 6.8.3.1", "anx/pnt_6.8.3.1"),
          Map.entry("point 8.1.2.3 point (c)", "anx/pnt_8.1.2.3/pnt_c"),
          Map.entry("article 18 point (e)", "art_18/pnt_e"),
          Map.entry("article 67 paragraph 1", "art_67/par_1"),
          Map.entry("annex I appendix 6 point 1", "anx/anx_I/app_6/pnt_1"),
          Map.entry("annex III point 3.8", "anx/anx_III/pnt_3/pnt_3.8"),
          Map.entry("annex III point 3.8 indent 5", "anx/anx_III/pnt_3/pnt_3.8/qstr_1/idt_5"));

  /**
   * A place, as the pages name it. For example, "point 8.1.2.3 point (c)". It does not start with
   * "the", so that "the neighbour point 1.2.2.3 point (a)" is not a place. The value is its eId.
   */
  @ParameterType("(?!the ).+")
  public String place(String words) {
    return Objects.requireNonNull(PLACES.get(words), () -> "No eId is given for " + words);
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
   * the occurrence has no tag of its own. The place is its eId.
   */
  public record TagRow(String act, Modification modification, @Nullable String takenFrom) {}

  @DataTableType
  public TagRow tag(Map<String, String> row) {
    var from = row.get("taken from");
    return new TagRow(
        act(cell(row, "act")),
        Modification.of(cell(row, "modification")),
        from == null ? null : place(from));
  }

  private static String cell(Map<String, String> row, String column) {
    return Objects.requireNonNull(row.get(column), column);
  }
}
