// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;

import gg.jte.output.StringOutput;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Compares the HTML written by Compose and jte. */
class SayTest {
  private static final Words ENGLISH = Words.in(Words.SOURCE);
  private static final Words PSEUDO = Words.pseudo();

  @ParameterizedTest
  @MethodSource("messages")
  void writesTheSameHtml(Words words, Message message) {
    assertThat(WordsFixtures.say(words, message)).isEqualTo(jte(words, message));
  }

  private static Stream<Arguments> messages() {
    var messages =
        List.of(
            Map.entry("plain words", Message.of("site.name")),
            Map.entry("data", Message.of("site.results").with("words", "A < B & \"C\"")),
            Map.entry("code", Message.of("site.results").with("words", new Code("A<B"))),
            Map.entry("link naming data", madeBy(Link.naming("/a", "2017/815"))),
            Map.entry(
                "external link",
                madeBy(Link.naming("https://eur-lex.europa.eu/?a=1&b=2", "2017/815").toEurLex())),
            Map.entry(
                "nested language override",
                Message.of("site.results")
                    .with(
                        "words",
                        Message.of("date.plain")
                            .with("day", LocalDate.of(2021, 3, 12))
                            .in(Locale.forLanguageTag("nl")))),
            Map.entry(
                "list with a link",
                madeBy(List.of(Link.naming("/a", "2017/815"), Message.of("site.label")))),
            Map.entry(
                "alternatives with code", madeBy(new Alternatives(List.of(new Code("A<B"), "C")))),
            Map.entry(
                "alternatives with a link",
                madeBy(new Alternatives(List.of(Link.naming("/a", "2017/815"), "C")))),
            Map.entry("plural", Message.of("provisions.count").with("count", 3)));
    return Stream.of(ENGLISH, PSEUDO)
        .flatMap(words ->
            messages.stream()
                .map(entry ->
                    Arguments.argumentSet(
                        words.language() + ", " + entry.getKey(), words, entry.getValue())));
  }

  @ParameterizedTest
  @MethodSource("titledLinks")
  void writesTheSameLinkWithDifferentTitleEscaping(Words words, String label) {
    var message =
        Message.of("date.plain")
            .with(
                "day",
                Link.saying("/compare?from=1&to=2", Message.of("site.label"))
                    .titled("Title \"A\" & <B>"));
    var compose = WordsFixtures.say(words, message);
    var jte = jte(words, message);
    var start = "<a href=\"/compare?from=1&amp;to=2\" title=\"";
    var end = "\">" + label + "</a>";

    assertThat(compose).isEqualTo("%sTitle &quot;A&quot; &amp; &lt;B&gt;%s", start, end);
    assertThat(jte).isEqualTo("%sTitle &#34;A&#34; &amp; &lt;B>%s", start, end);
    assertThat(Jsoup.parseBodyFragment(compose).body().html())
        .isEqualTo(Jsoup.parseBodyFragment(jte).body().html());
  }

  private static Stream<Arguments> titledLinks() {
    return Stream.of(
        Arguments.argumentSet("en-GB", ENGLISH, "Site"),
        Arguments.argumentSet("en-XA", PSEUDO, "Śít́é"));
  }

  @Test
  void escapesPlainTextInAnAttribute() {
    var message = Message.of("site.results").with("words", "A < B & \"C\"");
    var html = WordsFixtures.said(ENGLISH, message);

    assertThat(html)
        .isEqualTo("<span title=\"‹ Results for “A &lt; B &amp; &quot;C&quot;”\"></span>");
    assertThat(Jsoup.parseBodyFragment(html).body().child(0).attr("title"))
        .isEqualTo(ENGLISH.text(message));
  }

  private static Message madeBy(Object acts) {
    return Message.of("text.made.by").with("acts", acts);
  }

  private static String jte(Words words, Message message) {
    var out = new StringOutput();
    words.say(message).writeTo(out);
    return out.toString();
  }
}
