// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.SidenoteComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests each branch of the sidenote of a difference, on constructed sidenotes, with and without the
 * pieces that the view shares (SidenotePieces).
 */
class SidenoteWrittenTest {
  private static final Words WORDS = Words.in(Locale.UK);
  private static final Message MADE = Message.of("sidenote.act").with("act", "2026/449");
  private static final Message LATER =
      Message.of("sidenote.notApplying").with("act", "2026/449").with("day", "1 October 2026");
  private static final String HOVER = "2026/449 · OJ L, 2026/449, 2.3.2026";
  private static final SidenoteView NOTE = note(MADE, null, null, 1);

  @Test
  void onlyASidenoteThatWarnsHasTheAmberTone() {
    assertThat(plain(note(MADE, null, LATER, 1)).attr("data-tone")).isEqualTo("warn");
    assertThat(plain(NOTE).hasAttr("data-tone")).isFalse();
  }

  @Test
  void theOccurrenceIsNamedOnlyWhereAskedAndWhereItHasANumber() {
    assertThat(plain(NOTE).expectFirst("span.named").text()).isEqualTo("Annex II");
    assertThat(sidenote(shown("ANNEX II"), NOTE, null, false).select("span.named")).isEmpty();
    assertThat(sidenote(shown(""), NOTE, null, true).select("span.named")).isEmpty();
  }

  @Test
  void whoMadeItIsAMadeByWithPiecesASpanWithItsTitleWithoutAndNoTitleWithoutAHover() {
    var made = shared(note(MADE, HOVER, null, 1)).expectFirst("> made-by.made");
    assertThat(made.attr("data-published")).isEqualTo("published-1");
    assertThat(made.hasAttr("title")).isFalse();
    assertThat(made.text()).isEqualTo("2026/449");
    var titled = plain(note(MADE, HOVER, null, 1)).expectFirst("> span.made");
    assertThat(titled.attr("title")).isEqualTo(HOVER);
    assertThat(plain(NOTE).expectFirst("> span.made").hasAttr("title")).isFalse();
  }

  @Test
  void theLabelShowsOnlyWhenNobodyMadeItAndNoLineOfATableSaysIt() {
    var nobody = plain(note(null, null, null, 1));
    var cell = new SidenoteView.CellNote(List.of("t0-r2"), MADE, List.of(), null, null);
    var cells = new SidenoteView(null, Attribution.NONE, List.of(), null, null, List.of(cell));
    assertThat(nobody.expectFirst("> span.label").text()).isEqualTo("Inserted");
    assertThat(plain(NOTE).select("span.label")).isEmpty();
    assertThat(plain(cells).select("span.label")).isEmpty();
  }

  @Test
  void aChangeThatDoesNotApplyYetSaysSo() {
    var later = plain(note(MADE, null, LATER, 1));
    assertThat(later.expectFirst("> span.prospective").text()).isEqualTo(WORDS.text(LATER));
    assertThat(plain(NOTE).select("span.prospective")).isEmpty();
  }

  @Test
  void fewerThanSixDatesShowEachAsItIs() {
    var five = plain(note(MADE, null, null, 5));
    assertThat(five.select("> span.applies").eachText()).containsExactlyElementsOf(days(5));
    assertThat(five.select("details, shared-dates")).isEmpty();
  }

  @Test
  void sixDatesWithoutPiecesFoldWithTheirLinesInTheFold() {
    var six = plain(note(MADE, null, null, 6));
    var dates = six.expectFirst("> details.dates");
    assertThat(dates.expectFirst("> summary.dates-line").text()).isEqualTo("6 dates · show");
    assertThat(dates.select("> span.applies").eachText()).containsExactlyElementsOf(days(6));
    assertThat(six.select("shared-dates")).isEmpty();
  }

  @Test
  void sixDatesWithPiecesNameTheSharedListAndHoldNoLine() {
    var six = shared(note(MADE, null, null, 6));
    var dates = six.expectFirst("> shared-dates");
    assertThat(dates.attr("data-dates")).isEqualTo("dates-1");
    assertThat(dates.expectFirst("> details.dates > summary.dates-line").text())
        .isEqualTo("6 dates · show");
    assertThat(six.select("span.applies")).isEmpty();
  }

  @Test
  void eachLineOfATableHasItsCellsItsMakerItsProspectiveLineAndItsDates() {
    var cells =
        List.of(
            new SidenoteView.CellNote(
                List.of("t0-r2-c1", "t0-r2-c2"), MADE, dates(2), HOVER, LATER),
            new SidenoteView.CellNote(List.of("t0-r3"), MADE, dates(1), HOVER, null),
            new SidenoteView.CellNote(List.of("t0-r4"), MADE, List.of(), null, null));
    var note = new SidenoteView(MADE, Attribution.NONE, List.of(), null, null, cells);
    var plain = plain(note).select("li.cell-note");
    var shared = shared(note).select("li.cell-note");
    assertThat(plain.eachAttr("data-cell")).containsExactly("t0-r2-c1 t0-r2-c2", "t0-r3", "t0-r4");
    assertThat(plain.getFirst().expectFirst("> span.made").attr("title")).isEqualTo(HOVER);
    assertThat(plain.get(2).expectFirst("> span.made").hasAttr("title")).isFalse();
    assertThat(shared.getFirst().expectFirst("> made-by.made").attr("data-published"))
        .isEqualTo("published-1");
    assertThat(plain.getFirst().expectFirst("> span.prospective").text())
        .isEqualTo(WORDS.text(LATER));
    assertThat(plain.getFirst().select("> span.applies").eachText())
        .containsExactlyElementsOf(days(2));
  }

  @Test
  void aDifferenceWithoutASidenoteHasOnlyItsNumberItsNameAndItsLabel() {
    var aside = sidenote(shown("ANNEX II"), null, null, true);
    assertThat(aside.hasAttr("data-tone")).isFalse();
    assertThat(aside.children().eachAttr("class")).containsExactly("number", "named", "label");
    assertThat(aside.text()).isEqualTo("3 Annex II Inserted");
  }

  private static SidenoteView note(
      @Nullable Message made, @Nullable String hover, @Nullable Message prospective, int dates) {
    return new SidenoteView(made, Attribution.NONE, dates(dates), hover, prospective);
  }

  private static List<Message> dates(int count) {
    return IntStream.rangeClosed(1, count)
        .mapToObj(day -> Message.of("sidenote.when.from").with("day", day + " March 2026"))
        .toList();
  }

  private static List<String> days(int count) {
    return dates(count).stream().map(WORDS::text).toList();
  }

  private static DifferencesView.Shown shown(String num) {
    var annex = ComponentFixtures.annex();
    var difference =
        new Difference(
            annex.eId(),
            annex.kind(),
            new Difference.Sibling(annex.eId(), "annex", num),
            annex.shown(),
            0,
            0,
            annex.where(),
            annex.before(),
            annex.tags(),
            null,
            List.of());
    return new DifferencesView.Shown(3, difference, ComponentFixtures.label(difference));
  }

  private static Element plain(SidenoteView note) {
    return sidenote(shown("ANNEX II"), note, null, true);
  }

  private static Element shared(SidenoteView note) {
    return sidenote(shown("ANNEX II"), note, SidenotePieces.of(List.of(note)), true);
  }

  private static Element sidenote(
      DifferencesView.Shown shown,
      @Nullable SidenoteView note,
      @Nullable SidenotePieces pieces,
      boolean named) {
    return Jsoup.parse(SidenoteComponents.sidenote(WORDS, shown, note, pieces, named))
        .expectFirst("aside.sidenote");
  }
}
