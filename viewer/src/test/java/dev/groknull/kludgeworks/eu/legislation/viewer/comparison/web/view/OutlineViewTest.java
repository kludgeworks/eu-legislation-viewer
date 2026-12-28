// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Comparing;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Wording;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.OutlineView.Branch;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.OutlineView.Row;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Tests the comparison of the consolidations of 2015/1998 of 22 March and 1 October 2026 on the
 * outline of the October text, made by {@link OutlineView}. The comparison has the six amendments
 * by 2026/449: the points (c), (e) and (g) of 8.1.2.3 and of 9.1.2.3. Their sections are 8.1.2 and
 * 9.1.2, both with the heading Screening. A section is the occurrence with a rank that a point is
 * in.
 */
class OutlineViewTest {
  private static final Differ DIFFER = ComparisonServices.get(Differ.class);
  private static final Wording WORDING = ComparisonServices.get(Wording.class);

  static final OutlineView MARCH_TO_OCTOBER = outline("02015R1998-20260322", "02015R1998-20261001");

  @Test
  void countsTheDifferencesOnEachBranchDownToTheOccurrenceTheyAreIn() {
    assertThat(counted(MARCH_TO_OCTOBER.entries()))
        .containsExactly(
            "ANNEX 6",
            "8. IN-FLIGHT SUPPLIES 3",
            "8.1 SECURITY CONTROLS 3",
            "8.1.2 Screening 3",
            "9. AIRPORT SUPPLIES 3",
            "9.1 SECURITY CONTROLS 3",
            "9.1.2 Screening 3");
  }

  @Test
  void barsABranchesShareOfTheDifferencesAndJumpsToItsFirst() {
    var annex = find(MARCH_TO_OCTOBER.entries(), "ANNEX");
    assertThat(annex.bar()).isEqualTo(100);
    assertThat(annex.href()).isEqualTo("#difference-1");
    var airport = find(MARCH_TO_OCTOBER.entries(), "9. AIRPORT SUPPLIES");
    assertThat(airport.bar()).isEqualTo(50);
    assertThat(airport.href()).isEqualTo("#difference-4");
    assertThat(airport.barStyle()).isEqualTo("width: 50%");
  }

  @Test
  void listsTheDifferencesInAnOccurrencesPointsAsRowsByTheirOwnNum() {
    assertThat(find(MARCH_TO_OCTOBER.entries(), "8.1.2 Screening").rows())
        .extracting(row -> text(row.label()), Row::number)
        .containsExactly(tuple("(c)", 1), tuple("(e)", 2), tuple("(g)", 3));
    assertThat(find(MARCH_TO_OCTOBER.entries(), "9.1.2 Screening").rows())
        .extracting(Row::number)
        .containsExactly(4, 5, 6);
    assertThat(find(MARCH_TO_OCTOBER.entries(), "8.1 SECURITY CONTROLS").rows()).isEmpty();
  }

  @Test
  void listsNoRowsUnderAnOccurrenceWithMoreThanTwelve() {
    var twelve =
        IntStream.rangeClosed(1, 12).mapToObj(n -> new Row(num("(" + n + ")"), n)).toList();
    assertThat(OutlineView.listed(twelve)).hasSize(12);
    var thirteen = new ArrayList<>(twelve);
    thirteen.add(new Row(num("(13)"), 13));
    assertThat(OutlineView.listed(thirteen)).isEmpty();
  }

  @Test
  void leavesAnOccurrenceWithoutDifferencesUncountedAndWithoutAJump() {
    var general = find(MARCH_TO_OCTOBER.entries(), "8.1.1 Security controls — general provisions");
    assertThat(general.count()).isZero();
    assertThat(general.href()).isNull();
  }

  /**
   * 2022/1174 deleted Attachment 6-D and point 12.7.3 of the annex, and the text of 1 January 2026
   * keeps them as kept deletions. Its outline does not list them, so their 14 differences count
   * under the annex, where they stood.
   */
  @Test
  void countsADeletionThatTheLaterTextKeepsUnderTheSectionWhereItStood() {
    var later = text("06.02.1/02015R1998-20260101.xml");
    var differences =
        Comparing.differences(DIFFER, text("05.59/02015R1998-20211231.xml"), later).differences();

    assertThat(differences)
        .filteredOn(difference ->
            difference.eId().startsWith("anx/level_ATTACHMENT-6D")
                || difference.eId().equals("anx/pnt_12.7.3"))
        .hasSize(14)
        .allSatisfy(difference -> assertThat(difference.where().section()).isEqualTo("anx"));
    assertThat(
            OutlineView.of(LegalTexts.outline(later), differences, said(differences))
                .entries()
                .stream()
                .mapToInt(Branch::count)
                .sum())
        .isEqualTo(218);
  }

  private static Element text(String sample) {
    return LegalTexts.stored(LegalTexts.sample(sample));
  }

  private static String text(Message message) {
    return Words.in(Locale.UK).text(message);
  }

  /** The label and count of each branch with differences, depth first. */
  private static List<String> counted(List<Branch> branches) {
    return all(branches)
        .filter(branch -> branch.count() > 0)
        .map(branch -> branch.label() + " " + branch.count())
        .toList();
  }

  private static Branch find(List<Branch> branches, String label) {
    return all(branches).filter(branch -> branch.label().equals(label)).findFirst().orElseThrow();
  }

  private static Stream<Branch> all(List<Branch> branches) {
    return branches.stream()
        .flatMap(branch -> Stream.concat(Stream.of(branch), all(branch.entries())));
  }

  private static OutlineView outline(String from, String to) {
    var later = LegalTexts.stored(LegalTexts.sample("06.02.1/" + to + ".xml"));
    var earlier = LegalTexts.stored(LegalTexts.sample("06.02.1/" + from + ".xml"));
    var differences = Comparing.differences(DIFFER, earlier, later).differences();
    return OutlineView.of(LegalTexts.outline(later), differences, said(differences));
  }

  /** Returns what the nums of each of {@code differences} say, as the comparison reads them. */
  private static List<OutlineView.Said> said(List<Difference> differences) {
    return differences.stream()
        .map(each -> {
          var lead = each.before().lead();
          return new OutlineView.Said(read(each.shown()), lead == null ? "" : read(lead));
        })
        .toList();
  }

  private static String read(Element occurrence) {
    return occurrence.children().stream()
        .filter(child -> child.name().equals("num"))
        .findFirst()
        .map(WORDING::joined)
        .orElse("");
  }

  @Test
  void saysWhatARowIsForAReaderWhoDoesNotSeeIt() {
    assertThat(text(new Row(num("(c)"), 3).said())).isEqualTo("Difference 3, point (c)");
  }

  @Test
  void namesEachSubdivisionOfTheRailWithItsCount() {
    assertThat(MARCH_TO_OCTOBER.rail())
        .extracting(entry -> text(entry.label()), entry -> text(entry.title()))
        .containsExactly(
            tuple("8.", "8. IN-FLIGHT SUPPLIES · 3 differences"),
            tuple("9.", "9. AIRPORT SUPPLIES · 3 differences"));
  }

  private static Message num(String num) {
    return Message.of("outline.row.num").with("num", num);
  }

  @Test
  void shortensAPartsLabelForTheRail() {
    assertThat(text(OutlineView.shortened("ANNEX IV"))).isEqualTo("IV");
    assertThat(text(OutlineView.shortened("Article 3"))).isEqualTo("Art 3");
    assertThat(text(OutlineView.shortened("1. AIRPORT SECURITY"))).isEqualTo("1.");
    assertThat(text(OutlineView.shortened("ANNEX"))).isEqualTo("Anx");
    assertThat(text(OutlineView.shortened("PREAMBLE"))).isEqualTo("PREA.");
  }

  @Test
  void writesTheHeadTheRailAndTheEntriesOfTheOutlineOfTheComparison() {
    var outline =
        RecordedComparison.marchToOctober()
            .differencesView()
            .expectFirst("div.outlined > act-outline > nav.outline.counted");

    var follow = outline.expectFirst("> div.outline-top > p.outline-follow");
    assertThat(follow.attr("data-total")).isEqualTo("6");
    assertThat(follow.expectFirst("span.where").text()).isEqualTo("6 differences");
    var rail = outline.expectFirst("> div.rail-map");
    assertThat(rail.expectFirst("> span.rail-total").text()).isEqualTo("6");
    var stops = rail.select("> a.stop");
    assertThat(stops.eachAttr("href")).containsExactly("#difference-1", "#difference-4");
    assertThat(stops.eachAttr("data-first")).containsExactly("1", "4");
    assertThat(stops.eachAttr("title"))
        .containsExactly(
            "8. IN-FLIGHT SUPPLIES · 3 differences", "9. AIRPORT SUPPLIES · 3 differences");
    assertThat(stops.select("span").eachText()).containsExactly("8.", "9.");
    assertThat(stops.select("b.stop-count").eachText()).containsExactly("3", "3");

    var supplies = entry(outline, "8. IN-FLIGHT SUPPLIES");
    assertThat(supplies.hasClass("branch")).isTrue();
    var link = supplies.expectFirst("> a.goto.has");
    assertThat(link.attr("href")).isEqualTo("#difference-1");
    assertThat(link.expectFirst("span.bar > i.fill").attr("style")).isEqualTo("width: 50%");
    assertThat(link.expectFirst("span.n").text()).isEqualTo("3");
    assertThat(supplies.expectFirst("> details.subdivisions").hasAttr("open")).isTrue();

    var general =
        entry(outline, "8.1.1 Security controls — general provisions").expectFirst("> a.goto");
    assertThat(general.hasClass("has")).isFalse();
    assertThat(general.hasAttr("href")).isFalse();
    assertThat(general.select("span.bar")).isEmpty();
    assertThat(general.child(1).tagName()).isEqualTo("span");
    assertThat(general.child(1).attributes().size()).isZero();
    assertThat(general.child(1).childNodeSize()).isZero();
    assertThat(general.expectFirst("span.n").childNodeSize()).isZero();

    var closed = entry(outline, "1. AIRPORT SECURITY").expectFirst("> details.subdivisions");
    assertThat(closed.hasAttr("open")).isFalse();
    assertThat(closed.expectFirst("> summary.toggle > span.visually-hidden").text())
        .isEqualTo(text(Message.of("outline.subdivisions").with("name", "1. AIRPORT SECURITY")));

    var screening = entry(outline, "8.1.2 Screening");
    assertThat(screening.hasClass("branch")).isFalse();
    assertThat(screening.select("details")).isEmpty();
    var rows = screening.select("> ul.entries.rows > li.entry > a.goto");
    assertThat(rows.eachAttr("href"))
        .containsExactly("#difference-1", "#difference-2", "#difference-3");
    assertThat(rows.eachAttr("aria-label"))
        .containsExactly(
            "Difference 1, point (c)", "Difference 2, point (e)", "Difference 3, point (g)");
    assertThat(rows.select("span.label").eachText()).containsExactly("(c)", "(e)", "(g)");
    assertThat(rows.select("span.n").eachText()).containsExactly("1", "2", "3");
    assertThat(entry(outline, "8.1 SECURITY CONTROLS").select("> ul.rows")).isEmpty();
  }

  /** Returns the entry of {@code outline} whose link starts with {@code label}. */
  private static org.jsoup.nodes.Element entry(org.jsoup.nodes.Element outline, String label) {
    return outline.select("li.entry").stream()
        .filter(each -> each.expectFirst("> a.goto").text().startsWith(label))
        .findFirst()
        .orElseThrow(() -> new AssertionError("No entry " + label));
  }
}
