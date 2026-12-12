// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Compares the deletions of a comparison ({@code diff:del}) with the HTML that each fixture expects
 * ({@link ExpectedHtml}). It renders with the strict check of HTML.
 */
class DiffElementsTest {
  private static final TextId BEFORE = new TextId(10);
  private static final TextId AFTER = new TextId(20);
  private static final Set<String> BEFORE_FILES = Set.of("old.tif", "both.tif");
  private static final Set<String> AFTER_FILES = Set.of("new.tif", "both.tif");
  private static final ExpectedHtml EXPECTED = new ExpectedHtml("DiffElementsTest");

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
  void writesADeletion(String name, Element element) {
    EXPECTED.assertSame("deletion-" + ExpectedHtml.slug(name), compose(element));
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
    EXPECTED.assertSame("images-of-a-deletion", compose(element));
  }

  @Test
  void writesADeletedImageAsASpanWithNoTextBound() {
    var element = p(del(img("old.tif")));

    var html = Jsoup.parseBodyFragment(LegalTextFixtures.legalText(element));

    assertThat(html.select("del.diff > span.img").eachAttr("data-src")).containsExactly("old.tif");
    assertThat(html.select("img")).isEmpty();
  }

  @Test
  void excerptsKeepTheWordingWithoutDuplicatingTheTextsAnchors() {
    var occurrence =
        e(
            "occurrence",
            Map.of("kind", "point", "eId", "anx/pnt_a"),
            e("num", Map.of(), t("(a)")),
            p(t("The provision.")),
            e("footnote", Map.of("eId", "note_1", "marker", "1"), p(t("The footnote."))));

    var html = Jsoup.parseBodyFragment(LegalTextFixtures.excerpt(occurrence));

    assertThat(html.text()).isEqualTo("(a) The provision. (1) The footnote.");
    assertThat(html.select("[id]")).isEmpty();
  }

  private static String compose(Element element) {
    return LegalTextFixtures.inComparison(
        element,
        new ImageBinding(BEFORE, BEFORE_FILES, "v1"),
        new ImageBinding(AFTER, AFTER_FILES, "v1"));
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
