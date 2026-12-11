// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;

import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Compares the card of an example of the API that Compose writes with {@code apiExample.jte}. */
class ApiExampleCardTest {
  private static final TemplateEngine TEMPLATES =
      TemplateEngine.createPrecompiled(ContentType.Html);
  private static final Words WORDS = Words.in(Locale.UK);
  private static final ApiExamples RECORDED = RecordedApiExamples.all();

  @ParameterizedTest
  @MethodSource("examples")
  void writesTheSameHtmlAsTheTemplate(ApiExample example) {
    assertThat(ParsedHtml.tree(ApiExampleFixtures.apiExample(WORDS, example)))
        .isEqualTo(ParsedHtml.tree(jte(example)));
  }

  /**
   * The text of a block keeps its line breaks and its spaces as they are. A parser of HTML can
   * remove the first line break of a {@code pre}, so the test reads the HTML as it is written.
   */
  @ParameterizedTest
  @MethodSource("examples")
  void keepsTheLineBreaksAndSpacesOfEachBlock(ApiExample example) {
    assertThat(ParsedHtml.rawPreContents(ApiExampleFixtures.apiExample(WORDS, example)))
        .isEqualTo(ParsedHtml.rawPreContents(jte(example)))
        .hasSize(example.body() == null ? 2 : 3);
  }

  /**
   * Compose writes the class of an element after its other attributes, and jte writes them in the
   * order of the template. A parser reads the two as the same element.
   */
  @Test
  void writesTheClassAfterTheOtherAttributes() {
    var example = RECORDED.of("act/act");

    assertThat(ApiExampleFixtures.apiExample(WORDS, example))
        .contains("<pre data-tab=\"Response\" class=\"panel\">")
        .contains("<pre data-tab=\"Headers\" class=\"panel\">")
        .contains("<pre data-tab=\"curl\" class=\"panel\">");
    assertThat(jte(example)).contains("<pre class=\"panel\" data-tab=\"Response\">");
  }

  private static Stream<Arguments> examples() {
    return Stream.of(
        Arguments.argumentSet("a body", RECORDED.of("act/act")),
        Arguments.argumentSet("no body", RECORDED.of("act/lookup")),
        Arguments.argumentSet("a status of 400 or more", RECORDED.of("act/before-first-version")),
        Arguments.argumentSet(
            "line breaks and spaces at the start of a line",
            new ApiExample(
                "GET",
                "/api/acts/32015R1998",
                200,
                "OK",
                List.of(new ApiExample.Header("Content-Type", "application/hal+json")),
                "\n{\n  \"a\" : [ 1,\n    2 ],\n  \"b\" : \"<i> & 'c'\"\n}\n\n",
                "curl 'https://eu-law.groknull.dev/api' -i -X GET \\\n    -H 'Accept: a'")));
  }

  private static String jte(ApiExample example) {
    var output = new StringOutput();
    TEMPLATES.render("site/apiExample.jte", Map.of("example", example), output);
    return output.toString();
  }
}
