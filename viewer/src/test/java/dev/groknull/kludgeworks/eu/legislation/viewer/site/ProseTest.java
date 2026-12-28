// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/** One run of the prose of the API documentation, from inline Markdown to the page's HTML. */
class ProseTest {
  private static final Words WORDS = Words.in(Locale.UK);

  private static String html(String markdown) {
    return ProseFixture.prose(WORDS, markdown);
  }

  /** Each row is inline Markdown and the HTML that the prose writes for it. */
  @ParameterizedTest
  @MethodSource("written")
  void writesTheHtmlOfInlineMarkdown(String markdown, String expected) {
    assertThat(html(markdown)).isEqualTo(expected);
  }

  static Stream<Arguments> written() {
    var multiline =
        """

                The `self
                link` of each
                [resource and
                its `href`](#links).
        \s\s\s\s\
        """;
    return Stream.of(
        arguments("The act and its texts.", "The act and its texts."),
        arguments("The `href` of a link.", "The <span class=\"mono\">href</span> of a link."),
        arguments("See the [versions](#version).", "See the <a href=\"#version\">versions</a>."),
        arguments("[`av:events`](#events)", "<a href=\"#events\" class=\"mono\">av:events</a>"),
        arguments(
            "[the `self` link](#links)",
            "<a href=\"#links\">the <span class=\"mono\">self</span> link</a>"),
        arguments(
            "`_links`, `\"templated\" : true`, `{name}`, `art_6/par_2` and `#`",
            "<span class=\"mono\">_links</span>, <span class=\"mono\">\"templated\" :"
                + " true</span>, <span class=\"mono\">{name}</span>, <span"
                + " class=\"mono\">art_6/par_2</span> and <span class=\"mono\">#</span>"),
        arguments("a < b & c", "a &lt; b &amp; c"),
        // A multiline string gives the same words on one line.
        arguments(multiline, html("The `self link` of each [resource and its `href`](#links).")),
        arguments(" of the text.", " of the text."),
        arguments("The link ", "The link "),
        arguments("\u00a0x", "\u00a0x"),
        arguments("- one", "- one"),
        arguments("1. one", "1. one"),
        arguments("one\n- two\n1. three", "one - two 1. three"));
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
