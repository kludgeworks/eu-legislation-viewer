// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.OutlineComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.OutlineView.Branch;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.OutlineView.Row;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.util.List;
import java.util.Locale;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

/** Tests the entries of the outline of a comparison, on constructed branches. */
class OutlineWrittenTest {
  private static final Words WORDS = Words.in(Locale.UK);
  private static final Row ROW = new Row(Message.of("outline.row.num").with("num", "(c)"), 3);

  @Test
  void anEntryWithoutDifferencesHasNoBarNoCountAndNoJump() {
    var outline = outline(new Branch("8.1 SECURITY CONTROLS", 0, 0, 0, List.of(), List.of()));

    var link = outline.expectFirst("ul.entries > li.entry > a.goto");
    assertThat(link.hasClass("has")).isFalse();
    assertThat(link.hasAttr("href")).isFalse();
    assertThat(link.select("span.bar")).isEmpty();
    var empty = link.child(1);
    assertThat(empty.tagName()).isEqualTo("span");
    assertThat(empty.attributes().size()).isZero();
    assertThat(empty.childNodeSize()).isZero();
    assertThat(link.expectFirst("span.n").childNodeSize()).isZero();
  }

  @Test
  void anEntryWithDifferencesAndEntriesBelowItIsOpen() {
    var section = new Branch("8.1.2 Screening", 3, 50, 1, List.of(), List.of());
    var outline =
        outline(new Branch("8. IN-FLIGHT SUPPLIES", 3, 50, 1, List.of(), List.of(section)));

    var entry = outline.expectFirst("ul.entries > li.entry.branch");
    var link = entry.expectFirst("> a.goto.has");
    assertThat(link.attr("href")).isEqualTo("#difference-1");
    assertThat(link.expectFirst("span.bar > i.fill").attr("style")).isEqualTo("width: 50%");
    assertThat(link.expectFirst("span.n").text()).isEqualTo("3");
    var details = entry.expectFirst("> details.subdivisions");
    assertThat(details.hasAttr("open")).isTrue();
    assertThat(details.select("> ul.entries > li.entry > a.goto").text())
        .contains("8.1.2 Screening");
  }

  @Test
  void anEntryWithoutDifferencesAndEntriesBelowItIsClosed() {
    var section = new Branch("8.1.3 Protection", 0, 0, 0, List.of(), List.of());
    var outline =
        outline(new Branch("8.1 SECURITY CONTROLS", 0, 0, 0, List.of(), List.of(section)));

    var details = outline.expectFirst("li.entry.branch > details.subdivisions");
    assertThat(details.hasAttr("open")).isFalse();
    assertThat(details.expectFirst("> summary.toggle > span.visually-hidden").text())
        .isEqualTo(
            WORDS.text(Message.of("outline.subdivisions").with("name", "8.1 SECURITY CONTROLS")));
  }

  @Test
  void anEntryWithRowsAndNoEntriesBelowItListsThemWithoutAFold() {
    var outline = outline(new Branch("8.1.2 Screening", 1, 100, 3, List.of(ROW), List.of()));

    var entry = outline.expectFirst("ul.entries > li.entry");
    assertThat(entry.hasClass("branch")).isFalse();
    assertThat(entry.select("details")).isEmpty();
    var row = entry.expectFirst("> ul.entries.rows > li.entry > a.goto");
    assertThat(row.attr("href")).isEqualTo("#difference-3");
    assertThat(row.attr("aria-label")).isEqualTo(WORDS.text(ROW.said()));
    assertThat(row.expectFirst("span.label").text()).isEqualTo(WORDS.text(ROW.label()));
    assertThat(row.expectFirst("span.n").text()).isEqualTo("3");
  }

  @Test
  void anEntryWithNoRowsHasNoListOfRows() {
    var outline = outline(new Branch("8.1.2 Screening", 1, 100, 3, List.of(), List.of()));

    assertThat(outline.select("ul.rows")).isEmpty();
    assertThat(outline.select("ul.entries")).hasSize(1);
  }

  private static Document outline(Branch entry) {
    return Jsoup.parse(OutlineComponents.comparisonOutline(WORDS, List.of(entry)));
  }
}
