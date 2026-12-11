// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests the card of an example of the API: it shows the recorded exchange as it is. The request,
 * then a block for the body of the answer, its headers and the request as curl.
 */
class ApiExampleCardTest {
  private static final Words WORDS = Words.in(Locale.UK);
  private static final ApiExamples RECORDED = RecordedApiExamples.all();

  /** An example with line breaks and spaces at the start of a line, and characters to escape. */
  private static final ApiExample WRITTEN =
      new ApiExample(
          "GET",
          "/api/acts/32015R1998",
          200,
          "OK",
          List.of(new ApiExample.Header("Content-Type", "application/hal+json")),
          "\n{\n  \"a\" : [ 1,\n    2 ],\n  \"b\" : \"<i> & 'c'\"\n}\n\n",
          "curl 'https://eu-law.groknull.dev/api' -i -X GET \\\n    -H 'Accept: a'");

  /** Each block holds the text of the exchange exactly, with its line breaks and spaces. */
  @ParameterizedTest
  @MethodSource("examples")
  void showsTheRecordedExchangeAsItIs(ApiExample example) {
    var card = card(example);

    assertThat(card.select("figcaption.request > span").eachText())
        .containsExactly(
            example.method(), example.path(), example.status() + " " + example.reason());
    var expected = new ArrayList<String>();
    var tabs = new ArrayList<String>();
    if (example.body() != null) {
      expected.add(example.body());
      tabs.add("Response");
    }
    var headers =
        new StringBuilder("HTTP/1.1 %d %s\n".formatted(example.status(), example.reason()));
    example
        .headers()
        .forEach(header ->
            headers.append(header.name()).append(": ").append(header.value()).append('\n'));
    expected.add(headers.toString());
    tabs.addAll(List.of("Headers", "curl"));
    expected.add(example.curl());

    assertThat(card.select("pre.panel").eachAttr("data-tab")).containsExactlyElementsOf(tabs);
    assertThat(card.select("pre.panel > code").stream().map(Element::wholeText).toList())
        .containsExactlyElementsOf(expected);
  }

  /**
   * The text of a block is written as it is: a parser of HTML can remove the first line break of a
   * {@code pre}, so the test reads the HTML as it is written.
   */
  @Test
  void writesTheTextOfEachBlockAsItIs() {
    assertThat(HtmlParity.rawPreContents(ApiExampleFixtures.apiExample(WORDS, WRITTEN)))
        .containsExactly(
            "<code class=\"language-json\">\n{\n  \"a\" : [ 1,\n    2 ],\n"
                + "  \"b\" : \"&lt;i&gt; &amp; 'c'\"\n}\n\n</code>",
            "<code class=\"language-http\">HTTP/1.1 200 OK\nContent-Type: application/hal+json\n"
                + "</code>",
            "<code class=\"language-bash command\">curl 'https://eu-law.groknull.dev/api' -i -X GET"
                + " \\\n    -H 'Accept: a'</code>");
  }

  @Test
  void warnsOfAStatusOf400OrMore() {
    assertThat(card(RECORDED.of("act/before-first-version")).select(".status").attr("class"))
        .isEqualTo("status warn");
    assertThat(card(RECORDED.of("act/act")).select(".status").attr("class")).isEqualTo("status");
  }

  /** Compose writes the class of an element after its other attributes. */
  @Test
  void writesTheClassAfterTheOtherAttributes() {
    assertThat(ApiExampleFixtures.apiExample(WORDS, RECORDED.of("act/act")))
        .contains("<pre data-tab=\"Response\" class=\"panel\">")
        .contains("<pre data-tab=\"Headers\" class=\"panel\">")
        .contains("<pre data-tab=\"curl\" class=\"panel\">");
  }

  private static Element card(ApiExample example) {
    return Jsoup.parseBodyFragment(ApiExampleFixtures.apiExample(WORDS, example))
        .expectFirst("figure.api-example");
  }

  private static Stream<Arguments> examples() {
    return Stream.concat(
        RECORDED.byName().entrySet().stream()
            .map(entry -> Arguments.argumentSet(entry.getKey(), entry.getValue())),
        Stream.of(Arguments.argumentSet("line breaks, spaces and characters to escape", WRITTEN)));
  }
}
