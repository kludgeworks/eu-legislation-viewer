// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ApiResourceView;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ApiTermView;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HandbookContents;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.HtmlParity;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.SampleFrames;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Theme;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import gg.jte.Content;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Compares the frame of a page of reference in Compose ({@code Handbook}, {@code HandbookContents})
 * with its jte templates, which the documentation of the API still uses. The title of a resource is
 * data: the documentation of the API gives it, in English.
 */
class HandbookTest {
  private static final TemplateEngine TEMPLATES =
      TemplateEngine.createPrecompiled(ContentType.Html);
  private static final List<ApiResourceView> RESOURCES =
      List.of(
          new ApiResourceView("search", "Search", output -> {}),
          new ApiResourceView("history", "History", output -> {}));
  private static final List<ApiTermView> PROBLEMS =
      List.of(new ApiTermView("text-failed", output -> {}));
  private static final Content PARAGRAPH = out -> out.writeContent("<p>A &lt; B &amp; C</p>");

  @ParameterizedTest
  @MethodSource("contents")
  void writesTheSameContents(Words words, HandbookContents contents) {
    var compose = HandbookViewFixtures.handbookContents(words, contents);

    HtmlParity.assertSameHtml(
        compose,
        jte(
            "catalogue/components/handbookContents.jte",
            Map.of("words", words, "contents", contents)));
    assertThat(compose).startsWith("<nav ").doesNotContain("<!--");
  }

  @ParameterizedTest
  @MethodSource("words")
  void writesTheSameHandbook(Words words) {
    var frame = SampleFrames.of(Theme.DARK, "/about", null, words);
    var title = words.text("about.title");
    var contents = HandbookContents.ofDocs(RESOURCES, PROBLEMS);

    HtmlParity.assertSameDocument(
        HandbookViewFixtures.handbook(frame, title, contents),
        jte(
            "catalogue/handbook.jte",
            Map.of("frame", frame, "title", title, "contents", contents, "content", PARAGRAPH)));
  }

  private static Stream<Words> words() {
    return Stream.of(Words.in(Words.SOURCE), Words.pseudo());
  }

  private static Stream<Arguments> contents() {
    return words()
        .flatMap(words ->
            Stream.of(
                Arguments.argumentSet(
                    words.language() + ", About",
                    words,
                    HandbookContents.ofAbout(RESOURCES, PROBLEMS)),
                Arguments.argumentSet(
                    words.language() + ", API",
                    words,
                    HandbookContents.ofDocs(RESOURCES, PROBLEMS))));
  }

  private static String jte(String template, Map<String, Object> parameters) {
    var output = new StringOutput();
    TEMPLATES.render(template, parameters, output);
    return output.toString();
  }
}
