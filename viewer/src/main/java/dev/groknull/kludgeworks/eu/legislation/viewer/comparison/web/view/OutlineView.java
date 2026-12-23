// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * The outline of the later text, as the sidebar of a comparison shows it.
 *
 * <ul>
 *   <li>Each branch that leads to a difference has a bar and a count, and is open. The branch goes
 *       down to the occurrence in the outline that the difference is in, which is its section. For
 *       example, "8.1.2 Screening".
 *   <li>An occurrence with differences in its points lists them as rows, one level below it. A row
 *       shows the difference's own num, for example "(c)", never prefixed with "ANNEX", and the
 *       number of the difference. Each row jumps to its difference. An occurrence with more than
 *       {@value #ROWS} such differences lists none: its count is enough.
 *   <li>A difference in no section, for example a recital, is in none of the branches.
 * </ul>
 *
 * @param entries the outermost occurrences
 */
public record OutlineView(List<Branch> entries) {

  /**
   * The most rows an occurrence lists. An occurrence with more differences in its points lists
   * none.
   */
  static final int ROWS = 12;

  private static final String LABEL = "label";

  /** The key of a rail entry that is data only: a word of the subdivision's label. */
  private static final String OTHER = "outline.rail.other";

  public OutlineView {
    entries = List.copyOf(entries);
  }

  /**
   * Returns {@code outline} with {@code differences} counted. The differences are numbered from 1,
   * as in the Differences view. {@code said} gives what a num says, as the comparison reads it.
   */
  public static OutlineView of(
      Outline outline, List<Difference> differences, Function<Element, String> said) {
    var bySection = new HashMap<String, List<Numbered>>();
    for (var i = 0; i < differences.size(); i++) {
      var difference = differences.get(i);
      if (difference.where().section() != null) {
        bySection
            .computeIfAbsent(difference.where().section(), section -> new ArrayList<>())
            .add(new Numbered(i + 1, difference, row(difference, said)));
      }
    }
    return new OutlineView(branches(outline.entries(), bySection, differences.size()));
  }

  private static List<Branch> branches(
      List<Outline.Entry> entries, Map<String, List<Numbered>> bySection, int total) {
    var branches = new ArrayList<Branch>();
    for (var entry : entries) {
      var below = branches(entry.entries(), bySection, total);
      var own = bySection.getOrDefault(entry.eId(), List.of());
      var count = own.size() + below.stream().mapToInt(Branch::count).sum();
      var first =
          Stream.concat(own.stream().map(Numbered::number), below.stream().map(Branch::first))
              .filter(number -> number > 0)
              .min(Integer::compare)
              .orElse(0);
      var rows = new ArrayList<Row>();
      for (var numbered : own) {
        if (!numbered.difference().eId().equals(entry.eId())) {
          rows.add(new Row(numbered.row(), numbered.number()));
        }
      }
      var label = (entry.num() + " " + entry.heading()).strip();
      branches.add(
          new Branch(
              label.isEmpty() ? entry.kind() : label,
              count,
              total == 0 ? 0 : count * 100 / total,
              first,
              listed(rows),
              below));
    }
    return branches;
  }

  /** Returns {@code rows}, or none if there are more than {@value #ROWS}. */
  static List<Row> listed(List<Row> rows) {
    return rows.size() > ROWS ? List.of() : rows;
  }

  /**
   * Returns the label of the row of {@code difference}: its own num, for example "(c)". Without a
   * num, it is the num of the occurrence it opens with, if any. Without either, it is the
   * occurrence's position, short: "Art. 9, 2nd subpara.". Empty if it has none of these.
   */
  private static Message row(Difference difference, Function<Element, String> said) {
    var num = num(difference.shown(), said);
    var lead = difference.before().lead();
    var label = num.isEmpty() && lead != null ? num(lead, said) : num;
    var own = Message.of("outline.row.num").with("num", label);
    return label.isEmpty()
        ? Positions.row(difference.eId(), difference.occurrence().kind()).orElse(own)
        : own;
  }

  /**
   * Returns the num of {@code occurrence} as the text has it, for example "(c)". Empty if it has
   * none.
   */
  private static String num(Element occurrence, Function<Element, String> said) {
    return occurrence.children().stream()
        .filter(child -> child.name().equals("num"))
        .findFirst()
        .map(said)
        .orElse("");
  }

  private record Numbered(int number, Difference difference, Message row) {}

  /**
   * An occurrence in the outline.
   *
   * @param label its num and heading, for example "8.1.2 Screening"
   * @param count how many differences are in it. 0 if none.
   * @param bar its share of the differences of the comparison, in percent
   * @param first the number of the first difference in it, which it jumps to. 0 if none.
   * @param rows the differences in its points, one row each. Each row jumps to its difference. None
   *     if there are more than {@value OutlineView#ROWS}.
   * @param entries the occurrences below it
   */
  public record Branch(
      String label, int count, int bar, int first, List<Row> rows, List<Branch> entries) {

    public Branch {
      rows = List.copyOf(rows);
      entries = List.copyOf(entries);
    }

    /** Returns the link to its first difference. Returns null if it has no differences. */
    public @Nullable String href() {
      return first == 0 ? null : "#difference-" + first;
    }

    /** Returns the width of its bar, as a CSS style. */
    public String barStyle() {
      return "width: " + bar + "%";
    }
  }

  /**
   * Returns the entries of the rail that the outline collapses to: one for each subdivision with
   * differences, so that the rail still works as a map. In a comparison with differences in one
   * subdivision only, there is one entry for each section of that subdivision with differences.
   */
  public List<RailEntry> rail() {
    var subdivisions = entries.stream().filter(entry -> entry.count() > 0).toList();
    if (subdivisions.size() == 1) {
      var sections =
          subdivisions.getFirst().entries().stream().filter(entry -> entry.count() > 0).toList();
      if (sections.size() > 1) {
        subdivisions = sections;
      }
    }
    return subdivisions.stream()
        .map(subdivision ->
            new RailEntry(
                shortened(subdivision.label()),
                Message.of("outline.rail.title")
                    .with("label", subdivision.label())
                    .with("count", subdivision.count()),
                subdivision.count(),
                subdivision.first()))
        .toList();
  }

  /**
   * Returns a subdivision's label as short as a rail entry needs it. For example, "IV" for "ANNEX
   * IV", "Art 3" for "Article 3", or "1." for "1. AIRPORT SECURITY".
   */
  static Message shortened(String label) {
    var words = label.strip().split("\\s+", -1);
    if (words.length > 1 && words[0].equalsIgnoreCase("annex")) {
      return Message.of(OTHER).with(LABEL, words[1]);
    }
    if (words.length > 1 && words[0].equalsIgnoreCase("article")) {
      return Message.of("outline.rail.article").with("number", words[1]);
    }
    if (words[0].equalsIgnoreCase("annex")) {
      return Message.of("outline.rail.annex");
    }
    return Message.of(OTHER)
        .with(LABEL, words[0].length() <= 5 ? words[0] : words[0].substring(0, 4) + ".");
  }

  /**
   * An entry of the outline's rail.
   *
   * @param label its subdivision, short. For example, "IV".
   * @param title its subdivision in full, with its count. For example, "ANNEX IV · 549
   *     differences".
   * @param count how many differences the subdivision has
   * @param first the number of its first difference, which it jumps to
   */
  public record RailEntry(Message label, Message title, int count, int first) {

    /** Returns the link to its first difference. */
    public String href() {
      return "#difference-" + first;
    }
  }

  /**
   * A difference in the points of an occurrence, as a row of the outline.
   *
   * @param label the difference's own num, for example "(c)". For a difference with no num, its
   *     position, short: "Art. 9, 2nd subpara.".
   * @param number the number of the difference, which the row jumps to
   */
  public record Row(Message label, int number) {

    /** Returns what the row is, for a reader who does not see it: "Difference 3, point (c)". */
    public Message said() {
      return Message.of("outline.row").with("number", number).with(LABEL, label);
    }
  }
}
