// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.SynopsisWrittenComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Fold;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Passage;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Shown;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenoteView.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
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
  void aFoldThatOpensAsksForItsRowsAtItsAddress() {
    var fold = Jsoup.parse(SynopsisWrittenComponents.ledgerFold(WORDS, FOLD, SAME)).body().child(0);

    assertThat(fold.tagName() + "." + fold.className()).isEqualTo("details.ledger-fold");
    assertThat(fold.attr("hx-get")).isEqualTo("%s&%s", SAME, FOLD.query());
  }

  @Test
  void aFoldWhoseNeighboursAreKnownShowsThemWithTheFoldBetweenAfterTheFirst() {
    var neighbours = Map.of("anx/pnt_a", text("Point a"), "anx/pnt_d", text("Point d"));
    var rows = ledger(List.of(FOLD), neighbours).select("div.ledger > :not(.ledger-head)");

    assertThat(rows.eachAttr("class")).containsExactly("ledger-row", "ledger-fold", "ledger-row");
    var between = new Fold(Message.of("fold.show"), POINTS.subList(1, 3));
    assertThat(rows.get(1).attr("hx-get")).isEqualTo("%s&%s", SAME, between.query());
    assertThat(rows.get(2).text()).contains("Point d");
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
  void onlyTheFirstDifferenceHasNoMoveUpAndOnlyTheLastNoMoveDown() {
    var moves =
        ledger(List.of(shown(1, Kind.CHANGED), shown(2, Kind.CHANGED)), Map.of())
            .select("nav.moves");

    assertThat(moves.getFirst().child(0).hasClass("none")).isTrue();
    assertThat(moves.getFirst().child(1).tagName()).isEqualTo("a");
    assertThat(moves.get(1).child(0).tagName()).isEqualTo("a");
    assertThat(moves.get(1).child(1).hasClass("none")).isTrue();
  }

  @Test
  void theTextWithoutTheProvisionSaysThatItIsAbsent() {
    var rows =
        ledger(List.of(shown(1, Kind.INSERTED), shown(2, Kind.DELETED)), Map.of())
            .select("div.ledger-row[id^=difference-]");

    assertThat(rows.getFirst().select("> div.from > p.absent")).hasSize(1);
    assertThat(rows.getFirst().select("> div.to > p.absent")).isEmpty();
    assertThat(rows.get(1).select("> div.to > p.absent")).hasSize(1);
    assertThat(rows.get(1).select("> div.from > p.absent")).isEmpty();
  }

  @Test
  void theSidenoteDoesNotNameTheProvisionThatItsRowNames() {
    var what = ledger(List.of(shown(1, Kind.CHANGED)), Map.of()).expectFirst("div.what");

    assertThat(what.select("aside.sidenote")).hasSize(1);
    assertThat(what.select("span.named")).isEmpty();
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
    return Jsoup.parse(SynopsisWrittenComponents.synopsis(WORDS, view, ledger));
  }

  private static Shown shown(int number, Kind kind) {
    var difference = ComponentFixtures.difference(kind, "Point words");
    return new Shown(number, difference, ComponentFixtures.label(difference));
  }

  private static Sibling point(String letter) {
    return new Sibling("anx/pnt_" + letter, "point", "(" + letter + ")");
  }

  private static Element text(String words) {
    return new Element(
        "p", Map.of(), List.of(new Element("t", Map.of("v", words), List.of(), "")), "");
  }
}
