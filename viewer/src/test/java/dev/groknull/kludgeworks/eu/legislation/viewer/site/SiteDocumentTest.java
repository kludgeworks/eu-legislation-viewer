// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;

import gg.jte.Content;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.TextNode;
import org.jsoup.parser.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.web.MockHttpServletRequest;
import tools.jackson.databind.json.JsonMapper;

/** Compares the complete Compose site document with the precompiled JTE template. */
class SiteDocumentTest {
  private static final TemplateEngine TEMPLATES =
      TemplateEngine.createPrecompiled(ContentType.Html);
  private static final Frame.Results RESULTS =
      new Frame.Results("A < B & C", "/?q=A%20%3C%20B%20%26%20C&type=regulation");
  private static final Content PARAGRAPH = out -> out.writeContent("<p>A &lt; B &amp; C</p>");
  private static final Content EXTRA_HEAD =
      out -> out.writeContent("<meta name=\"robots\" content=\"noindex\">");

  @ParameterizedTest
  @MethodSource("pages")
  void writesTheSameDocument(
      Frame frame, boolean search, boolean extraHead, BiFunction<Frame, String, String> render) {
    var title = frame.words().text("site.name") + " < & >";
    var raw = render.apply(frame, title);
    var compose = Jsoup.parse(raw);
    var jte = Jsoup.parse(jte(frame, title, search, extraHead));

    HtmlParity.assertSameHtml(compose, jte);

    // The full page also keeps the exact text of the template apart from its indentation.
    assertThat(textWithoutIndentation(compose))
        .containsExactlyElementsOf(textWithoutIndentation(jte));
    assertThat(compose.select("svg.icon > circle, svg.icon > rect, svg.icon > path"))
        .noneMatch(shape -> shape.tag().is(Tag.SeenSelfClose));
    assertThat(raw).startsWith("<!doctype html><html").doesNotContain("<!--");

    var importMaps = compose.select("head script[type=importmap]");
    assertThat(importMaps).hasSize(1);
    var imports = importMaps.getFirst().data();
    assertThat(imports).isEqualTo(frame.assets().imports());
    assertThat(JsonMapper.shared().readTree(imports).isObject()).isTrue();

    assertThat(compose.head().select("link[rel=stylesheet]"))
        .hasSameSizeAs(jte.head().select("link[rel=stylesheet]"));
    assertThat(compose.head().select("script[src]"))
        .hasSameSizeAs(jte.head().select("script[src]"));
  }

  private static List<String> textWithoutIndentation(Element root) {
    return root.nodeStream()
        .filter(TextNode.class::isInstance)
        .map(TextNode.class::cast)
        .filter(text ->
            !text.isBlank()
                || !(text.previousSibling() instanceof Element
                    || text.nextSibling() instanceof Element))
        .map(TextNode::getWholeText)
        .toList();
  }

  private static Stream<Arguments> pages() {
    return Stream.of(Words.in(Words.SOURCE), Words.pseudo())
        .flatMap(words -> {
          var assets = Frame.Assets.of(new MockHttpServletRequest());
          var here = "/?q=rail&type=regulation";
          var withResults = new Frame(Theme.DARK, here, assets, RESULTS, words);
          var withoutResults = new Frame(Theme.SYSTEM, here, assets, null, words);
          BiFunction<Frame, String, String> standard = SiteDocumentFixtures::siteDocument;
          BiFunction<Frame, String, String> withoutSearch = SiteDocumentFixtures::withoutSearch;
          BiFunction<Frame, String, String> withHead = SiteDocumentFixtures::withHead;
          return Stream.of(
              Arguments.argumentSet(
                  words.language() + ", results", withResults, true, false, standard),
              Arguments.argumentSet(
                  words.language() + ", no results", withoutResults, true, false, standard),
              Arguments.argumentSet(
                  words.language() + ", no search", withResults, false, false, withoutSearch),
              Arguments.argumentSet(
                  words.language() + ", extra head", withResults, true, true, withHead));
        });
  }

  private static String jte(Frame frame, String title, boolean search, boolean extraHead) {
    var output = new StringOutput();
    TEMPLATES.render(
        "site/page.jte",
        Map.of(
            "frame", frame,
            "title", title,
            "search", search,
            "head", extraHead ? EXTRA_HEAD : (Content) ignored -> {},
            "content", PARAGRAPH),
        output);
    return output.toString();
  }
}
