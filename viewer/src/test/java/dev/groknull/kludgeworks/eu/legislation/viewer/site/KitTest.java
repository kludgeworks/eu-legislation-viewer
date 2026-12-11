// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.Test;

/** Checks the exact HTML written by the site helpers. */
class KitTest {
  private final Words words = Words.in(Locale.UK);

  @Test
  void writesHtmxAndSseAttributesAndThePartial() {
    assertThat(KitFixtures.htmx(words, Swap.OuterHtml))
        .isEqualTo(
            "<hx-partial hx-target=\"#notice\" hx-swap=\"outerHTML\"><div id=\"notice\""
                + " hx-get=\"/notice\" hx-target=\"closest aside\" hx-swap=\"outerMorph\""
                + " hx-trigger=\"load\" hx-select=\"#message\" hx-preserve=\"\""
                + " hx-sse:connect=\"/events\" hx-sse:close=\"done\">Notice</div></hx-partial>");
    assertThat(KitFixtures.htmx(words, Swap.InnerHtml))
        .isEqualTo(
            "<hx-partial hx-target=\"#notice\" hx-swap=\"innerHTML\"><div id=\"notice\""
                + " hx-get=\"/notice\" hx-target=\"closest aside\" hx-swap=\"outerMorph\""
                + " hx-trigger=\"load\" hx-select=\"#message\" hx-preserve=\"\""
                + " hx-sse:connect=\"/events\" hx-sse:close=\"done\">Notice</div></hx-partial>");
  }

  @Test
  void writesAriaRoleAndDataAttributes() {
    assertThat(KitFixtures.attrs(words))
        .isEqualTo(
            "<div aria-label=\"Text &amp; dates\" aria-pressed=\"false\" aria-current=\"page\""
                + " aria-hidden=\"true\" role=\"group\" data-text-kind=\"summary\">Summary</div>");
  }

  @Test
  void writesTheHtmlElementsWithTheirAttributesAndContent() {
    assertThat(KitFixtures.html(words))
        .isEqualTo(
            "<details id=\"changes\"><summary>Changes</summary>"
                + "<figure class=\"entry\"><figcaption>Publication</figcaption>"
                + "<time datetime=\"2026-12-11\">11 December</time><strong>Corrected</strong>"
                + "<del>Pending</del><u>Show</u></figure></details>");
  }

  @Test
  void writesThePageContentsElementWithItsAttributesAndContent() {
    assertThat(KitFixtures.elements(words))
        .isEqualTo("<page-contents class=\"beside\">Contents</page-contents>");
  }

  @Test
  void writesTheAspectsMembersAndValuesOfTheApiDocumentation() {
    assertThat(KitFixtures.apiDocParts(words))
        .isEqualTo(
            "<h4 id=\"members\" class=\"aspect\">Members</h4>"
                + "<dl class=\"api-members wide\">"
                + "<dt class=\"name\">celex</dt><dd class=\"meaning\">Its CELEX number.</dd>"
                + "<dt id=\"comparisons\" class=\"name\">av:comparisons</dt>"
                + "<dd class=\"meaning\"><dl class=\"api-members\">"
                + "<dt class=\"name\">from</dt><dd class=\"meaning\">The first day.</dd>"
                + "</dl></dd>"
                + "<dt class=\"name\">failure</dt><dd class=\"meaning\">"
                + "<ul id=\"failures\" class=\"values\">"
                + "<li><span class=\"mono\">no-formex</span></li><li>error</li></ul></dd></dl>");
  }

  @Test
  void writesADeferredScriptAndAModuleScript() {
    assertThat(KitFixtures.scripts(words))
        .isEqualTo(
            "<script src=\"/js/a.js\" defer></script>"
                + "<script type=\"module\" src=\"/js/b.js\"></script>");
  }
}
