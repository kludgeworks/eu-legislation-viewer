// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.OutlineHeadComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.OutlineView.Branch;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.util.List;
import java.util.Locale;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

/** Tests the head and the rail of a comparison's outline, on constructed outlines. */
class OutlineHeadWrittenTest {
  private static final Words WORDS = Words.in(Locale.UK);

  @Test
  void aComparisonWithNoDifferencesHasNoLineThatFollowsTheReader() {
    var head = Jsoup.parse(OutlineHeadComponents.outlineHead(WORDS, 0));

    assertThat(head.select("div.outline-top button.outline-rail[aria-pressed=false]")).hasSize(1);
    assertThat(head.select("p.outline-follow")).isEmpty();
  }

  @Test
  void theLineThatFollowsTheReaderHasTheTotal() {
    var head = Jsoup.parse(OutlineHeadComponents.outlineHead(WORDS, 3));

    var follow = head.expectFirst("div.outline-top > p.outline-follow");
    assertThat(follow.attr("data-total")).isEqualTo("3");
    assertThat(follow.expectFirst("span.where").text())
        .isEqualTo(WORDS.text(Message.of("outline.count").with("count", 3)));
  }

  @Test
  void theRailHasOneStopForEachSubdivisionWithDifferences() {
    var outline =
        new OutlineView(
            List.of(branch("ANNEX I", 2, 1), branch("ANNEX II", 0, 0), branch("Article 3", 1, 3)));
    var rail = Jsoup.parse(OutlineHeadComponents.outlineRail(WORDS, outline, 3));

    assertThat(rail.expectFirst("div.rail-map > span.rail-total").text()).isEqualTo("3");
    var stops = rail.select("div.rail-map > a.stop");
    var entries = outline.rail();
    assertThat(stops).hasSize(entries.size());
    for (var i = 0; i < entries.size(); i++) {
      var stop = stops.get(i);
      var entry = entries.get(i);
      assertThat(stop.attr("href")).isEqualTo(entry.href());
      assertThat(stop.attr("data-first")).isEqualTo(String.valueOf(entry.first()));
      assertThat(stop.attr("title")).isEqualTo(WORDS.text(entry.title()));
      assertThat(stop.expectFirst("b.stop-count").text()).isEqualTo(String.valueOf(entry.count()));
    }
    assertThat(stops.select("span").eachText()).containsExactly("I", "Art 3");
  }

  private static Branch branch(String label, int count, int first) {
    return new Branch(label, count, count * 100 / 3, first, List.of(), List.of());
  }
}
