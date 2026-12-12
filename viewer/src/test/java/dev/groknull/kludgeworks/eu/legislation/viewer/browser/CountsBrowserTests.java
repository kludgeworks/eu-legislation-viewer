// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.browser;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CountsBrowserTests extends ViewerBrowserTest {
  @Test
  void countsWrappedLinesAndInlineTextAboveTheLegalText() {
    page()
        .setContent(
            """
            <style>
              body { font: 16px/24px monospace; }
              .wrap { width: 7ch; }
              .visually-hidden { position: absolute; top: 200px; clip-path: inset(50%); }
            </style>
            <div class="count"><b>Two</b> <span>parts</span></div>
            <div class="count wrap"><span style="display: contents">one two three</span></div>
            <div class="count" style="visibility: hidden">Hidden</div>
            <div id="law">Legal text</div>
            <div>After the law</div>
            <div class="visually-hidden">For screen readers</div>
            <div style="position: absolute; top: 850px">Below the first screen</div>
            <div id="later" style="position: absolute; top: 900px">Other legal text</div>
            """);

    assertThat(PageCounts.linesBefore(page(), "#law")).isEqualTo(3);
    assertThat(PageCounts.linesBefore(page(), "#later")).isEqualTo(5);
    assertThat(PageCounts.elements(page(), ".count")).isEqualTo(3);
  }
}
