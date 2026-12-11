// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static dev.groknull.kludgeworks.eu.legislation.viewer.site.HtmlParity.assertSameLegalText;
import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.testing.LegalTextDiagnosticsKt;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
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

/** Checks the Compose legal-text views on the same fixtures as the JTE renderer. */
class TextElementsTest {
  private static final LegalRenderer HTML =
      new LegalRenderer(TemplateEngine.createPrecompiled(ContentType.Html));
  private static final TextId TEXT = new TextId(7);
  private static final String FILE = "map & cross-section.tif";
  private static final String ENTRY = "def_1";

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
  void writesTheArticleAsJteDoes(String name, Element article) {
    assertParity(article);
  }

  @Test
  void writesListsWithAndWithoutASeparator() {
    assertParity(e("list", Map.of("kind", "none"), e("p", Map.of(), t("A list block"))));
    assertParity(e("list", Map.of()));
    assertParity(e("list", Map.of("kind", "none", "separator", ":")));
    var empty = e("list", Map.of("separator", ""), e("occurrence", Map.of()));
    var compose = LegalTextFixtures.legalText(empty);
    assertSameLegalText(compose, jte(HTML, empty));
    assertThat(compose).contains(">  <span class=\"separator\"></span> </div>");
  }

  @Test
  void writesDefinitionPartsInTemplateOrderAndBypassesOnlyTheEntryOverride() {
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
    var overridden =
        HTML.instead(
            Map.of(
                ENTRY,
                (occurrence, renderer) ->
                    out -> {
                      out.writeContent("instead ");
                      renderer.children(occurrence).writeTo(out);
                    }));

    var compose = LegalTextDiagnosticsKt.overridden(definitions, ENTRY);
    assertSameLegalText(compose, jte(overridden, definitions));
    assertThat(compose)
        .contains("occurrence occurrence-definition numbered", "id=\"def_1\"", "data-depth=\"2\"")
        .contains("</text-tag><span class=\"num\">1.</span><span class=\"num\">a.</span> ")
        .contains(" <span class=\"separator\">&lt;&amp;</span> <p class=\"norm\">First line</p>")
        .contains("<p class=\"norm\">instead nested</p>");

    var ordinary =
        e("list", Map.of("kind", "none"), e("occurrence", Map.of("eId", ENTRY), t("item")));
    assertSameLegalText(
        LegalTextDiagnosticsKt.overridden(ordinary, ENTRY), jte(overridden, ordinary));
    assertThat(LegalTextDiagnosticsKt.overridden(ordinary, ENTRY)).contains(">instead item</div>");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "1000",
        "1234567890",
        "999",
        "001000",
        "-1000",
        "+1000",
        "9999.1",
        "١٢٣٤",
        "1 000",
        ""
      })
  void writesNumbersAsJteDoes(String value) {
    assertParity(e("p", Map.of(), t("value "), e("number", Map.of("v", value)), t(" units")));
  }

  @Test
  void writesNoBreakSpacesInLargeNumbers() {
    assertThat(LegalTextFixtures.legalText(e("number", Map.of("v", "1234567"))))
        .isEqualTo("1\u00A0234\u00A0567");
  }

  @Test
  void writesQuotesWithEitherBothOrNeitherMark() {
    assertParity(
        e(
            "quote",
            Map.of("startQuote", "« ", "endQuote", " »"),
            t("Quoted "),
            e("emphasis", Map.of("kind", "italic"), t("words"))));
    assertParity(e("quote", Map.of("startQuote", "<"), t("word")));
    assertParity(e("quote", Map.of("endQuote", ">"), t("word")));
    assertParity(e("quote", Map.of(), t("word")));
    assertParity(e("quote", Map.of("startQuote", "", "endQuote", "")));
    assertParity(e("quote", Map.of()));
  }

  @Test
  void writesTagDataAsJteDoes() {
    assertParity(e("tag", Map.of("amendingAct", "32024R0001", "modification", "replaced")));
    assertParity(e("tag", Map.of("amendingAct", "", "modification", "")));
    var escaped = e("tag", Map.of("amendingAct", "A\"<&>"));
    assertParity(escaped);
    assertThat(jte(HTML, escaped))
        .isEqualTo(
            "<text-tag class=\"tag\" role=\"button\" tabindex=\"0\""
                + " data-act=\"A&#34;&lt;&amp;>\"></text-tag>");
    assertThat(LegalTextFixtures.legalText(escaped))
        .isEqualTo(
            "<text-tag role=\"button\" tabindex=\"0\" data-act=\"A&quot;&lt;&amp;&gt;\""
                + " class=\"tag\"></text-tag>");
    assertParity(e("tag", Map.of("modification", "inserted")));
    assertParity(e("tag", Map.of()));
  }

  @ParameterizedTest
  @ValueSource(strings = {"character", "form", "formula", "signature", "techDesign", "other", ""})
  void writesImageAltKeysAsJteDoes(String content) {
    var attributes = Map.of("src", FILE, "content", content);
    assertBoundParity(e("img", attributes), Set.of(FILE), "v 1");
    assertBoundParity(figure(attributes), Set.of(FILE), "v 1");
  }

  @Test
  void writesAvailableImagesAndFallsBackForMissingImages() {
    for (var image : new Element[] {e("img", Map.of("src", FILE)), figure(Map.of("src", FILE))}) {
      assertParity(image);
      assertBoundParity(image, Set.of(), "v1");
      assertBoundParity(image, Set.of(FILE), null);
    }
    for (var name : new String[] {"img", "figure"}) {
      assertBoundParity(e(name, Map.of()), Set.of(FILE), "v1");
      assertBoundParity(e(name, Map.of("src", "")), Set.of(""), "v1");
      assertBoundParity(e(name, Map.of("src", " ")), Set.of(" "), "v1");
      assertBoundParity(e(name, Map.of("src", "\u00A0")), Set.of("\u00A0"), "v1");
      assertBoundParity(e(name, Map.of("content", "signature")), Set.of(FILE), "v1");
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

  /** Compares a fixture with no images bound. */
  private static void assertParity(Element element) {
    assertSameLegalText(LegalTextFixtures.legalText(element), jte(HTML, element));
  }

  /** Compares a fixture with the same bound images in both renderers. */
  @SuppressWarnings("NullAway") // The JTE renderer accepts null for an unversioned image URL.
  private static void assertBoundParity(
      Element element, Set<String> files, @Nullable String version) {
    assertSameLegalText(
        LegalTextFixtures.withImages(element, TEXT, files, version),
        jte(HTML.forText(TEXT, files, version), element));
  }

  /** Makes an element from its stored attributes and children. */
  private static Element e(String name, Map<String, String> attributes, Element... children) {
    return new Element(name, attributes, List.of(children), "");
  }

  /** Makes one node of running text. */
  private static Element t(String value) {
    return e("t", Map.of("v", value));
  }

  /** Returns the HTML of an element from the reference renderer. */
  private static String jte(LegalRenderer renderer, Element element) {
    var out = new StringOutput();
    renderer.element(element).writeTo(out);
    return out.toString();
  }
}
