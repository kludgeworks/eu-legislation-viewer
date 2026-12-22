// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** One run of the prose of the API documentation, from inline Markdown to the page's HTML. */
class ProseTest {
  private static final Words WORDS = Words.in(Locale.UK);

  private static String html(String markdown) {
    return ProseFixture.prose(WORDS, markdown);
  }

  @Test
  void writesPlainText() {
    assertThat(html("The act and its texts.")).isEqualTo("The act and its texts.");
  }

  @Test
  void writesACodeSpanInMonospace() {
    assertThat(html("The `href` of a link."))
        .isEqualTo("The <span class=\"mono\">href</span> of a link.");
  }

  @Test
  void writesALinkAsTheCaptureOfMainHasIt() {
    assertThat(html("See the [versions](#version)."))
        .isEqualTo("See the <a href=\"#version\">versions</a>.");
  }

  @Test
  void writesALinkAroundOneCodeSpanAsAMonospaceLink() {
    assertThat(html("[`av:events`](#events)"))
        .isEqualTo("<a href=\"#events\" class=\"mono\">av:events</a>");
  }

  @Test
  void writesTheTextAndTheCodeSpanInsideALink() {
    assertThat(html("[the `self` link](#links)"))
        .isEqualTo("<a href=\"#links\">the <span class=\"mono\">self</span> link</a>");
  }

  @Test
  void keepsTheTextOfCodeSpansLiteral() {
    assertThat(html("`_links`, `\"templated\" : true`, `{name}`, `art_6/par_2` and `#`"))
        .isEqualTo(
            "<span class=\"mono\">_links</span>, <span class=\"mono\">\"templated\" :"
                + " true</span>, <span class=\"mono\">{name}</span>, <span"
                + " class=\"mono\">art_6/par_2</span> and <span class=\"mono\">#</span>");
  }

  @Test
  void escapesTheTextOnce() {
    assertThat(html("a < b & c")).isEqualTo("a &lt; b &amp; c");
  }

  @Test
  void writesAMultilineStringAsTheSameWordsOnOneLine() {
    //noinspection TextBlockMigration
    var multiline =
        "\n"
            + "        The `self\n"
            + "        link` of each\n"
            + "        [resource and\n"
            + "        its `href`](#links).\n"
            + "    ";
    assertThat(html(multiline))
        .isEqualTo(html("The `self link` of each [resource and its `href`](#links)."));
  }

  @Test
  void keepsOneSpaceAtAnEdgeWithNoLineBreak() {
    assertThat(html(" of the text.")).isEqualTo(" of the text.");
    assertThat(html("The link ")).isEqualTo("The link ");
  }

  @Test
  void addsNoSpaceForANoBreakSpaceAtAnEdge() {
    assertThat(html("\u00a0x")).isEqualTo("\u00a0x");
  }

  @Test
  void writesAListMarkerAtTheStartOfALineAsText() {
    assertThat(html("- one")).isEqualTo("- one");
    assertThat(html("1. one")).isEqualTo("1. one");
    assertThat(html("one\n- two\n1. three")).isEqualTo("one - two 1. three");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "*a*",
        "**a**",
        "<b>a</b>",
        "![a](b.png)",
        "a\\\nb",
        "a\n\nb",
        "",
        "[a](#b \"title\")",
        "a ` b",
        "[a](#b",
        "A backtick \\` here.",
        "A backtick &#96; here.",
        "<https://example.org/a>",
        "<a@b.eu>",
        "[](#a)",
        "[a]()"
      })
  void failsOnWhatTheProseDoesNotAllow(String markdown) {
    assertThatThrownBy(() -> html(markdown))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining(markdown);
  }
}
