// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static dev.groknull.kludgeworks.eu.legislation.viewer.site.HtmlParity.assertSameLegalText;
import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Compares the deletions of a comparison ({@code diff:del}) and its folded rows ({@code diff:rows})
 * with their jte templates. The Compose side renders with the strict check of HTML.
 */
class DiffElementsTest {
  private static final TextId BEFORE = new TextId(10);
  private static final TextId AFTER = new TextId(20);
  private static final Set<String> BEFORE_FILES = Set.of("old.tif", "both.tif");
  private static final Set<String> AFTER_FILES = Set.of("new.tif", "both.tif");
  private static final LegalRenderer JTE =
      new LegalRenderer(TemplateEngine.createPrecompiled(ContentType.Html))
          .forComparison(BEFORE, BEFORE_FILES, AFTER, AFTER_FILES, "v1");

  /** Deletions of words, of a formula and of images, in a paragraph. */
  static Stream<Arguments> deletions() {
    return Stream.of(
        Arguments.of("words between significant spaces", p(t("Before "), del(t(" old  ")), t("."))),
        Arguments.of(
            "a formula",
            p(
                t("Where "),
                del(
                    e(
                        "m:math",
                        Map.of(),
                        e(
                            "m:mrow",
                            Map.of(),
                            e("m:mi", Map.of(), t("x")),
                            e("m:mo", Map.of(), t("<")),
                            e("m:mn", Map.of(), t("2"))))))),
        Arguments.of(
            "images of the earlier text and of both texts",
            p(del(img("old.tif"), t(" "), img("both.tif"), img("new.tif")), img("both.tif"))),
        Arguments.of("an empty deletion", p(del())),
        Arguments.of(
            "a deletion in a deletion",
            p(del(t("a"), del(img("old.tif")), e("emphasis", Map.of("kind", "bold"), t("b"))))));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("deletions")
  void writesADeletionAsJteDoes(String name, Element element) {
    assertSameLegalText(compose(element), jte(element));
  }

  @Test
  void takesTheImagesOfADeletionFromTheEarlierText() {
    var element = p(del(img("both.tif"), img("old.tif"), img("new.tif")), img("both.tif"));

    var html = Jsoup.parseBodyFragment(compose(element));

    assertThat(html.select("del.diff img.img").eachAttr("src"))
        .containsExactly("/images/10/both.tif?v=v1", "/images/10/old.tif?v=v1");
    assertThat(html.select("del.diff span.img").eachAttr("data-src")).containsExactly("new.tif");
    assertThat(html.select("p > img.img").eachAttr("src"))
        .containsExactly("/images/20/both.tif?v=v1");
    assertSameLegalText(compose(element), jte(element));
  }

  @Test
  void writesADeletedImageAsASpanWithNoTextBound() {
    var element = p(del(img("old.tif")));

    var html = Jsoup.parseBodyFragment(LegalTextFixtures.legalText(element));

    assertThat(html.select("del.diff > span.img").eachAttr("data-src")).containsExactly("old.tif");
    assertThat(html.select("img")).isEmpty();
  }

  /** Folded rows in a table, beside rows, and in a row group. */
  static Stream<Arguments> foldedRows() {
    var rows = e("diff:rows", Map.of("columns", "3", "rows", "12", "href", "/rows?a=1&b=<2>"));
    return Stream.of(
        Arguments.of("between rows", e("table", Map.of(), row("a"), rows, row("b"))),
        Arguments.of("alone in a table", e("table", Map.of(), rows)),
        Arguments.of(
            "in a row group with a heading",
            e(
                "table",
                Map.of(),
                e("rowGroup", Map.of("columns", "3"), e("heading", Map.of(), t("Rates")), rows))),
        Arguments.of(
            "with no attributes", e("table", Map.of(), e("diff:rows", Map.of()), row("a"))));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("foldedRows")
  void writesFoldedRowsAsJteDoes(String name, Element table) {
    var compose = compose(table);
    assertSameLegalText(compose, jte(table));
    assertThat(compose).contains("<tbody>");
  }

  @Test
  void writesTheFoldedRowsWithTheirKeysAndTheirAddress() {
    var table =
        e(
            "table",
            Map.of(),
            e("diff:rows", Map.of("columns", "3", "rows", "12", "href", "/rows?a=1")));

    var button =
        Jsoup.parseBodyFragment(compose(table))
            .selectFirst("tr.rows-fold > td[colspan=3] > button");

    assertThat(button).isNotNull();
    Objects.requireNonNull(button);
    assertThat(button.attr("type")).isEqualTo("button");
    assertThat(button.attr("hx-get")).isEqualTo("/rows?a=1");
    assertThat(button.attr("hx-target")).isEqualTo("closest tr");
    assertThat(button.attr("hx-swap")).isEqualTo("outerHTML");
    assertThat(button.select("viewer-says").eachAttr("data-key"))
        .containsExactly("fold.rows", "fold.rows.show");
    assertThat(button.select("viewer-says").eachAttr("data-rows")).containsExactly("12");
  }

  private static String compose(Element element) {
    return LegalTextFixtures.inComparison(
        element,
        new ImageBinding(BEFORE, BEFORE_FILES, "v1"),
        new ImageBinding(AFTER, AFTER_FILES, "v1"));
  }

  private static String jte(Element element) {
    var out = new StringOutput();
    JTE.element(element).writeTo(out);
    return out.toString();
  }

  private static Element row(String words) {
    return e("tr", Map.of(), e("td", Map.of(), t(words)), e("td", Map.of()), e("td", Map.of()));
  }

  private static Element p(Element... children) {
    return e("p", Map.of(), children);
  }

  private static Element del(Element... children) {
    return e("diff:del", Map.of(), children);
  }

  private static Element img(String src) {
    return e("img", Map.of("src", src, "content", "formula"));
  }

  private static Element e(String name, Map<String, String> attributes, Element... children) {
    return new Element(name, attributes, List.of(children), "");
  }

  private static Element t(String value) {
    return e("t", Map.of("v", value));
  }
}
