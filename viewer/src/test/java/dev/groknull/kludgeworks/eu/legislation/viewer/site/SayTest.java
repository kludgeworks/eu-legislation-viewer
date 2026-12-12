// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** How {@code Say} and {@code said} write a message in HTML. */
class SayTest {
  private static final Words ENGLISH = Words.in(Words.SOURCE);
  private static final Words PSEUDO = Words.pseudo();

  @ParameterizedTest
  @MethodSource("titledLinks")
  void escapesTheTitleOfALink(Words words, String label) {
    var message =
        Message.of("about.what.source")
            .with(
                "api",
                Link.saying("/compare?from=1&to=2", Message.of("site.label"))
                    .titled("Title \"A\" & <B>"));
    var compose = WordsFixtures.say(words, message);
    var start = "<a href=\"/compare?from=1&amp;to=2\" title=\"";
    var end = "\">" + label + "</a>";

    assertThat(compose).contains("%sTitle &quot;A&quot; &amp; &lt;B&gt;%s".formatted(start, end));
    assertThat(Jsoup.parseBodyFragment(compose).body().select("a").attr("title"))
        .isEqualTo("Title \"A\" & <B>");
  }

  private static Stream<Arguments> titledLinks() {
    return Stream.of(
        Arguments.argumentSet("en-GB", ENGLISH, "Site"),
        Arguments.argumentSet("en-XA", PSEUDO, "Śít́é"));
  }

  @Test
  void escapesPlainTextInAnAttribute() {
    var message = Message.of("about.what.source").with("api", "A < B & \"C\"");
    var html = WordsFixtures.said(ENGLISH, message);

    assertThat(html).endsWith(" A &lt; B &amp; &quot;C&quot;.\"></span>");
    assertThat(Jsoup.parseBodyFragment(html).body().child(0).attr("title"))
        .isEqualTo(ENGLISH.text(message));
  }
}
