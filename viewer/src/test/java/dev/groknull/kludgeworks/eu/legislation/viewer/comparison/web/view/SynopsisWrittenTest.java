// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ComparisonViews;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.SynopsisWrittenComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Fold;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Passage;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenoteView.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBindings;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests how the Synopsis, its rows and its folds are written, on constructed differences and
 * neighbours of 2015/1998 between its consolidations of 22 March and 1 October 2026.
 */
class SynopsisWrittenTest {
  private static final Words WORDS = Words.in(Locale.UK);
  private static final String SAME = "/eli/reg_impl/2015/1998/eng/compare/same?from=2026-03-22";
  private static final CompareAddress PAGE =
      CompareAddress.ofFragment(
          "/eli/reg_impl/2015/1998/eng/compare/synopsis",
          LocalDate.of(2026, 3, 22),
          LocalDate.of(2026, 10, 1),
          null,
          null);
  private static final List<Sibling> POINTS =
      List.of(point("a"), point("b"), point("c"), point("d"));
  private static final Fold FOLD = new Fold(Message.of("fold.show"), POINTS);
  private static final History ORIGINAL =
      new History(Message.of("sidenote.history.original"), null);

  @Test
  void aFoldThatDoesNotOpenIsOneCellWithNoAddress() {
    var fold = Jsoup.parse(SynopsisWrittenComponents.ledgerFold(WORDS, FOLD, "")).body().child(0);

    assertThat(fold.tagName() + "." + fold.className()).isEqualTo("div.ledger-fold");
    assertThat(fold.children()).hasSize(1);
    assertThat(fold.select("[hx-get]")).isEmpty();
  }

  @Test
  void aFoldWhoseNeighboursAreNotAllKnownIsOneFold() {
    var neighbours = Map.of("anx/pnt_a", text("Point a"));
    var rows = ledger(List.of(FOLD), neighbours).select("div.ledger > :not(.ledger-head)");

    assertThat(rows.eachAttr("class")).containsExactly("ledger-fold");
    assertThat(rows.getFirst().attr("hx-get")).isEqualTo("%s&%s", SAME, FOLD.query());
  }

  @Test
  void aNeighbourShowsWhatLastMadeItAndFromWhenItApplies() {
    var applies =
        new History(
            Message.of("sidenote.history.original"),
            Message.of("sidenote.when.from").with("day", LocalDate.of(2026, 3, 22)));

    assertThat(history(null)).isEmpty();
    assertThat(history(ORIGINAL)).isEqualTo("As in the original act");
    assertThat(history(applies)).isEqualTo("As in the original act · applies from 22 March 2026");
  }

  @Test
  void alignsTheTwoTextsByProvisionWithTheNeighboursOfEachDifference() {
    var synopsis = RecordedComparison.marchToOctober().synopsisView();

    assertThat(synopsis.select("nav.views [aria-current]").eachText()).containsExactly("Synopsis");
    assertThat(synopsis.select(".ledger-head .day").eachText())
        .containsExactly("the law on 22 March 2026", "the law on 1 October 2026");
    assertThat(synopsis.select(".ledger-row[id^=difference-]")).hasSize(6);
    var first = synopsis.expectFirst("#difference-1");
    var provision = first.expectFirst(".provision");
    assertThat(provision.ownText()).isEqualTo("8.1.2.3(c)");
    assertThat(provision.select(".n").text()).isEqualTo("difference 1 of 6");
    assertThat(first.select(".from ins.diff").text())
        .isEqualTo(first.select(".to ins.diff").text())
        .isNotEmpty();
    assertThat(first.select(".what .made").text()).isEqualTo("Replaced by 2026/449");
    var moves = first.expectFirst(".what nav.moves");
    assertThat(moves.child(0).hasClass("none")).isTrue();
    assertThat(moves.select("a").eachAttr("href")).containsExactly("#difference-2");
    var last = synopsis.expectFirst("#difference-6 .what nav.moves");
    assertThat(last.child(0).tagName()).isEqualTo("a");
    assertThat(last.child(1).hasClass("none")).isTrue();

    var rows = synopsis.select("div.ledger > :not(.ledger-head)");
    var fold = rows.indexOf(synopsis.expectFirst("details.ledger-fold"));
    assertThat(rows.get(fold - 1).select(".provision").text()).isEqualTo("1.");
    assertThat(rows.get(fold + 1).select(".provision").text()).isEqualTo("8.1.2.2");
    assertThat(synopsis.select(".ledger-fold > summary").eachText())
        .containsExactly(
            "Points 1.0 to 8.1.2.1 (427 provisions) — no differences · show",
            "Points 8.1.3 to 9.1.2.1 — no differences · show",
            "Point 9.1.3 to attachment 12-O — no differences · show");
    assertThat(synopsis.select("details.ledger-fold").eachAttr("hx-get").getFirst())
        .isEqualTo(
            "/eli/reg_impl/2015/1998/eng/compare/same?from=2026-03-22&to=2026-10-01"
                + "&first=anx%2Fpnt_1.0&last=anx%2Fpnt_8.1.2.1");
    var same = synopsis.select(".ledger-row[data-kind=same]");
    assertThat(same.select(".provision").eachText())
        .containsSubsequence("8.1.2.2", "8.1.2.3(a)", "8.1.2.3(b)", "8.1.2.3(d)", "8.1.2.3(f)");
    var a =
        same.stream()
            .filter(row -> row.select(".provision").text().equals("8.1.2.3(a)"))
            .findFirst()
            .orElseThrow();
    assertThat(a.select(".from").text()).isEqualTo(a.select(".to").text());
    assertThat(a.select(".history").text())
        .isEqualTo(
            "As in the original act · applies from 1 February 2016 · Article 2 of 2015/1998 ↗"
                + " (opens EUR-Lex)");
  }

  private static String history(@Nullable History history) {
    return Jsoup.parse(
            SynopsisWrittenComponents.neighbour(WORDS, point("a"), text("Point a"), history))
        .expectFirst("div.ledger-row > div.history")
        .text();
  }

  private static Document ledger(List<Passage> passages, Map<String, Element> neighbours) {
    var view =
        new ComparedView(
            new DifferencesView(
                Message.of("differences.count").with("count", 2), passages, List.of(1, 2)),
            new OutlineView(List.of()),
            Map.of(),
            SidenotePieces.of(List.of()),
            PAGE,
            ControlsView.views(PAGE, ComparisonView.SYNOPSIS),
            new ControlsView.Legend(false, false, false, null));
    var ledger =
        new SynopsisLedger(
            neighbours, Map.of(), LocalDate.of(2026, 3, 22), LocalDate.of(2026, 10, 1), SAME);
    return Jsoup.parse(
        ComparisonViews.synopsis(WORDS, view, ledger, new ImageBindings(null, null)));
  }

  private static Sibling point(String letter) {
    return new Sibling("anx/pnt_" + letter, "point", "(" + letter + ")");
  }

  private static Element text(String words) {
    return new Element(
        "p", Map.of(), List.of(new Element("t", Map.of("v", words), List.of(), "")), "");
  }
}
