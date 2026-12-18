// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.FrameComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

/** Tests the frame of a view of a comparison, on a constructed comparison with no difference. */
class FrameWrittenTest {
  private static final Words WORDS = Words.in(Locale.UK);
  private static final CompareAddress PAGE =
      CompareAddress.ofFragment(
          "/eli/reg_impl/2015/1998/eng/compare/differences",
          LocalDate.of(2026, 3, 22),
          LocalDate.of(2026, 10, 1),
          null,
          null);
  private static final ComparedView NONE =
      new ComparedView(
          new DifferencesView(
              Message.of("differences.count").with("count", 0), List.of(), List.of()),
          new OutlineView(List.of()),
          Map.of(),
          SidenotePieces.of(List.of()),
          PAGE,
          ControlsView.views(PAGE, ComparisonView.WHOLE),
          new ControlsView.Legend(false, false, false, null));

  @Test
  void theOutlineOfAComparisonWithNoDifferenceHasNoLineThatFollowsTheReader() {
    var frame = Jsoup.parse(FrameComponents.comparedFrame(WORDS, NONE, "whole"));

    var outline = frame.expectFirst("div.outlined > act-outline > nav.outline.counted");
    assertThat(outline.attr("aria-label")).isEqualTo(WORDS.text("outline.label"));
    assertThat(outline.select("> div.outline-top > p.outline-head")).hasSize(1);
    assertThat(outline.select("p.outline-follow")).isEmpty();
    assertThat(outline.select("> div.rail-map > span.rail-total").text()).isEqualTo("0");
    assertThat(outline.select("> ul.entries > li")).isEmpty();
  }

  @Test
  void theViewHasItsCodeThenTheEmptyPiecesTheControlsAndTheContent() {
    var frame = Jsoup.parse(FrameComponents.comparedFrame(WORDS, NONE, "whole"));

    var view = frame.expectFirst("div.outlined > div.differences");
    assertThat(view.attr("data-view")).isEqualTo("whole");
    var children = view.children();
    assertThat(children.stream().map(each -> each.tagName() + "." + each.className()))
        .containsExactly("template.", "div.controls", "p.content");
    assertThat(children.getFirst().id()).isEqualTo("sidenote-pieces");
    assertThat(children.getFirst().childNodes()).isEmpty();
    assertThat(view.select("> div.controls a.view[aria-current=page]").attr("data-view"))
        .isEqualTo("whole");
  }
}
