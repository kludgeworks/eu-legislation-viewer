// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ControlsComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Tests the legend of the controls of a comparison, on constructed legends. */
class ControlsWrittenTest {
  private static final Words WORDS = Words.in(Locale.UK);
  private static final CompareAddress PAGE =
      CompareAddress.ofFragment(
          "/eli/reg_impl/2015/1998/eng/compare/differences",
          LocalDate.of(2026, 3, 22),
          LocalDate.of(2026, 10, 1),
          null,
          null);
  private static final DifferencesView DIFFERENCES =
      new DifferencesView(Message.of("differences.count").with("count", 2), List.of(), List.of());

  @ParameterizedTest
  @CsvSource({
    "false, false, false, , ",
    "true, false, false, span.legend > ins.diff, differences.legend.inserted",
    "false, true, false, span.legend > del.diff, differences.legend.deleted",
    "false, false, true, span.legend > span.corrected > ins.diff, differences.legend.corrigendum"
  })
  void theLegendShowsTheSampleOfEachKindThatTheViewShowsAndNoOther(
      boolean inserted,
      boolean deleted,
      boolean corrected,
      @Nullable String sample,
      @Nullable String key) {
    var legend = controls(ComparisonView.DIFFERENCES, legend(inserted, deleted, corrected, null));

    if (sample == null || key == null) {
      assertThat(legend.select("span.legend")).isEmpty();
    } else {
      assertThat(legend.select("span.legend .diff")).hasSize(1);
      assertThat(legend.expectFirst(sample).text()).isEqualTo(WORDS.text(key));
    }
  }

  private static ControlsView.Legend legend(
      boolean inserted, boolean deleted, boolean corrected, @Nullable String by) {
    return new ControlsView.Legend(inserted, deleted, corrected, by);
  }

  private static Document controls(ComparisonView shown, ControlsView.Legend legend) {
    return Jsoup.parse(
        ControlsComponents.controls(WORDS, DIFFERENCES, ControlsView.views(PAGE, shown), legend));
  }
}
