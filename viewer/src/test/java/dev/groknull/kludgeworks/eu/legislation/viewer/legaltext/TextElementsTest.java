// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.testing.LegalTextDiagnosticsKt;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Checks the text, lists, numbers, quotes, tags and images of the legal text against the HTML that
 * each fixture expects ({@link ExpectedHtml}).
 */
class TextElementsTest {
  private static final TextId TEXT = new TextId(7);
  private static final String FILE = "map & cross-section.tif";
  private static final String ENTRY = "def_1";
  private static final ExpectedHtml EXPECTED = new ExpectedHtml("TextElementsTest");

  /** Text and journal header branches, with generic rows as the visible contents. */
  static Stream<Arguments> articles() {
    return Stream.of(
        Arguments.of(
            "issue and page",
            article(
                "original",
                "en",
                Map.of("series", "L", "date", "2015-11-14", "number", "299", "page", "1"))),
        Arguments.of(
            "L series",
            article(
                "original",
                "fr",
                Map.of("series", "L", "date", "2024-08-01", "document", "2024/2181"))),
        Arguments.of(
            "C series",
            article(
                "original",
                "en",
                Map.of("series", "C", "date", "2024-08-01", "document", "2024/4016"))),
        Arguments.of(
            "consolidated",
            article(
                "consolidated",
                "en",
                Map.of("series", "L", "date", "2024-08-01", "document", "2024/2181"))),
        Arguments.of(
            "no publication", e("legalText", Map.of("kind", "original", "xml:lang", "en"))),
        Arguments.of("empty text", e("legalText", Map.of())));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("articles")
  void writesTheArticle(String name, Element article) {
    assertExpected("article-" + ExpectedHtml.slug(name), article);
  }

  @Test
  void writesListsWithAndWithoutASeparator() {
    assertExpected(
        "list-block", e("list", Map.of("kind", "none"), e("p", Map.of(), t("A list block"))));
    assertExpected("list-empty", e("list", Map.of()));
    assertExpected("list-separator-only", e("list", Map.of("kind", "none", "separator", ":")));
    var empty = e("list", Map.of("separator", ""), e("occurrence", Map.of()));
    var compose = LegalTextFixtures.legalText(empty);
    EXPECTED.assertSame("list-empty-separator", compose);
    assertThat(compose).contains(">  <span class=\"separator\"></span> </div>");
  }

  @Test
  void writesDefinitionPartsInOrderAndBypassesOnlyTheEntryOverride() {
    var entry =
        e(
            "occurrence",
            Map.of("kind", "definition", "eId", ENTRY, "depth", "2", "numbered", "true"),
            e("heading", Map.of(), t("Term")),
            e("p", Map.of(), t("First line")),
            e("num", Map.of(), t("1.")),
            e("tag", Map.of("amendingAct", "32024R0001", "modification", "inserted")),
            e("num", Map.of(), t("a.")),
            e("heading", Map.of(), t(" Other term")),
            e("p", Map.of(), e("occurrence", Map.of("eId", ENTRY), t("nested"))));
    var definitions =
        e("list", Map.of("kind", "none", "separator", "<&"), entry, e("p", Map.of(), t("After")));
    var compose = LegalTextDiagnosticsKt.overridden(definitions, ENTRY);
    EXPECTED.assertSame("definition-entries", compose);
    assertThat(compose)
        .contains("occurrence occurrence-definition numbered", "id=\"def_1\"", "data-depth=\"2\"")
        .contains("</text-tag><span class=\"num\">1.</span><span class=\"num\">a.</span> ")
        .contains(" <span class=\"separator\">&lt;&amp;</span> <p class=\"norm\">First line</p>")
        .contains("<p class=\"norm\">instead nested</p>");

    var ordinary =
        e("list", Map.of("kind", "none"), e("occurrence", Map.of("eId", ENTRY), t("item")));
    EXPECTED.assertSame("definition-ordinary", LegalTextDiagnosticsKt.overridden(ordinary, ENTRY));
    assertThat(LegalTextDiagnosticsKt.overridden(ordinary, ENTRY)).contains(">instead item</div>");
  }

  /** Numbers that are grouped and numbers that stay as written. */
  static Stream<Arguments> numbers() {
    return Stream.of(
        Arguments.of("thousand", "1000"),
        Arguments.of("billions", "1234567890"),
        Arguments.of("hundreds", "999"),
        Arguments.of("leading zeros", "001000"),
        Arguments.of("minus", "-1000"),
        Arguments.of("plus", "+1000"),
        Arguments.of("decimal", "9999.1"),
        Arguments.of("arabic digits", "١٢٣٤"),
        Arguments.of("grouped", "1 000"),
        Arguments.of("empty", ""));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("numbers")
  void writesNumbers(String name, String value) {
    assertExpected(
        "number-" + ExpectedHtml.slug(name),
        e("p", Map.of(), t("value "), e("number", Map.of("v", value)), t(" units")));
  }

  @Test
  void writesNoBreakSpacesInLargeNumbers() {
    assertThat(LegalTextFixtures.legalText(e("number", Map.of("v", "1234567"))))
        .isEqualTo("1\u00A0234\u00A0567");
  }

  @Test
  void writesQuotesWithEitherBothOrNeitherMark() {
    assertExpected(
        "quote-both-marks",
        e(
            "quote",
            Map.of("startQuote", "« ", "endQuote", " »"),
            t("Quoted "),
            e("emphasis", Map.of("kind", "italic"), t("words"))));
    assertExpected("quote-start-only", e("quote", Map.of("startQuote", "<"), t("word")));
    assertExpected("quote-end-only", e("quote", Map.of("endQuote", ">"), t("word")));
    assertExpected("quote-no-marks", e("quote", Map.of(), t("word")));
    assertExpected("quote-empty-marks", e("quote", Map.of("startQuote", "", "endQuote", "")));
    assertExpected("quote-empty", e("quote", Map.of()));
  }

  @Test
  void writesTagData() {
    assertExpected(
        "tag-replaced", e("tag", Map.of("amendingAct", "32024R0001", "modification", "replaced")));
    assertExpected("tag-empty-values", e("tag", Map.of("amendingAct", "", "modification", "")));
    var escaped = e("tag", Map.of("amendingAct", "A\"<&>"));
    assertExpected("tag-escaped", escaped);
    assertThat(LegalTextFixtures.legalText(escaped))
        .isEqualTo(
            "<text-tag role=\"button\" tabindex=\"0\" data-act=\"A&quot;&lt;&amp;&gt;\""
                + " class=\"tag\"></text-tag>");
    assertExpected("tag-modification-only", e("tag", Map.of("modification", "inserted")));
    assertExpected("tag-empty", e("tag", Map.of()));
  }

  @ParameterizedTest
  @ValueSource(strings = {"character", "form", "formula", "signature", "techDesign", "other", ""})
  void writesImageAltKeys(String content) {
    var attributes = Map.of("src", FILE, "content", content);
    var kind = content.isEmpty() ? "none" : ExpectedHtml.slug(content);
    assertBoundExpected("img-alt-" + kind, e("img", attributes), Set.of(FILE), "v 1");
    assertBoundExpected("figure-alt-" + kind, figure(attributes), Set.of(FILE), "v 1");
  }

  @Test
  void writesAvailableImagesAndFallsBackForMissingImages() {
    for (var image : new Element[] {e("img", Map.of("src", FILE)), figure(Map.of("src", FILE))}) {
      assertExpected(image.name() + "-not-bound", image);
      assertBoundExpected(image.name() + "-not-registered", image, Set.of(), "v1");
      assertBoundExpected(image.name() + "-no-version", image, Set.of(FILE), null);
    }
    for (var name : new String[] {"img", "figure"}) {
      assertBoundExpected(name + "-no-src", e(name, Map.of()), Set.of(FILE), "v1");
      assertBoundExpected(name + "-empty-src", e(name, Map.of("src", "")), Set.of(""), "v1");
      assertBoundExpected(name + "-blank-src", e(name, Map.of("src", " ")), Set.of(" "), "v1");
      assertBoundExpected(
          name + "-no-break-space-src", e(name, Map.of("src", "\u00A0")), Set.of("\u00A0"), "v1");
      assertBoundExpected(
          name + "-signature-no-src", e(name, Map.of("content", "signature")), Set.of(FILE), "v1");
    }
    assertThat(
            LegalTextFixtures.withImages(e("img", Map.of("src", FILE)), TEXT, Set.of(FILE), "v 1"))
        .startsWith("<img ")
        .contains("src=\"/images/7/map%20%26%20cross-section.tif?v=v%201\"")
        .endsWith(">")
        .doesNotEndWith("/>")
        .doesNotContain("</img>");
  }

  /** An article with a hidden publication and visible preface and preamble. */
  private static Element article(String kind, String language, Map<String, String> publication) {
    return e(
        "legalText",
        Map.of("kind", kind, "xml:lang", language),
        e("source", Map.of(), e("publication", publication)),
        e("preface", Map.of(), e("longTitle", Map.of(), e("p", Map.of(), t("Regulation")))),
        e("preamble", Map.of(), e("p", Map.of(), t("Whereas"))));
  }

  /** A figure with its caption, which uses a parent-specific row. */
  private static Element figure(Map<String, String> attributes) {
    return e("figure", attributes, e("caption", Map.of(), t("Cross-section")));
  }

  /** Compares a fixture, with no images bound, with its expected HTML. */
  private static void assertExpected(String fixture, Element element) {
    EXPECTED.assertSame(fixture, LegalTextFixtures.legalText(element));
  }

  /** Compares a fixture, with the images {@code files} of a text bound, with its expected HTML. */
  private static void assertBoundExpected(
      String fixture, Element element, Set<String> files, @Nullable String version) {
    EXPECTED.assertSame(fixture, LegalTextFixtures.withImages(element, TEXT, files, version));
  }

  /** Makes an element from its stored attributes and children. */
  private static Element e(String name, Map<String, String> attributes, Element... children) {
    return new Element(name, attributes, List.of(children), "");
  }

  /** Makes one node of running text. */
  private static Element t(String value) {
    return e("t", Map.of("v", value));
  }
}
