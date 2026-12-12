// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import gg.jte.output.StringOutput;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Tests the pieces of a legal text that a jte page fills ({@code pieces}), and {@link LegalHtml},
 * which fills them, against the HTML that each fixture expects ({@link ExpectedHtml}).
 */
class LegalHtmlTest {
  private static final TextId BEFORE = new TextId(10);
  private static final TextId AFTER = new TextId(20);
  private static final Set<String> BEFORE_FILES = Set.of("old.tif", "both.tif");
  private static final Set<String> AFTER_FILES = Set.of("new.tif", "both.tif");
  private static final LegalHtml HTML =
      new LegalHtml().forComparison(BEFORE, BEFORE_FILES, AFTER, AFTER_FILES, "v1");
  private static final ImageBinding AFTER_IMAGES = new ImageBinding(AFTER, AFTER_FILES, "v1");
  private static final ImageBinding BEFORE_IMAGES = new ImageBinding(BEFORE, BEFORE_FILES, "v1");
  private static final ExpectedHtml EXPECTED = new ExpectedHtml("LegalHtmlTest");

  @Test
  void withNoHolesIsOnePieceOfTheHtmlOfTheText() {
    var text = text();

    var pieces = LegalTextViews.pieces(text, AFTER_IMAGES, BEFORE_IMAGES, Set.of(), false);

    assertThat(pieces).hasSize(1);
    assertThat(((LegalPiece.Html) pieces.getFirst()).getHtml())
        .isEqualTo(LegalTextViews.html(List.of(text), AFTER_IMAGES));
  }

  @Test
  void aHoleForTheRootIsTheWholeTextUnlessItIsWrittenAsItIs() {
    var article = occurrence("art_1", p(t("Words.")));

    var hole = LegalTextViews.pieces(article, null, null, Set.of("art_1"), false);
    var asIs = LegalTextViews.pieces(article, null, null, Set.of("art_1"), true);

    assertThat(hole).hasSize(1);
    assertThat(((LegalPiece.Hole) hole.getFirst()).getOccurrence()).isSameAs(article);
    assertThat(((LegalPiece.Hole) hole.getFirst()).getDeleted()).isFalse();
    assertThat(asIs).hasSize(1);
    assertThat(((LegalPiece.Html) asIs.getFirst()).getHtml())
        .isEqualTo(LegalTextViews.html(article));
  }

  @Test
  void rendersAnOccurrenceWithoutAnEIdWithOverrides() {
    var article = e("occurrence", Map.of("kind", "article"));
    var html = HTML.instead(Map.of("art_9", (element, renderer) -> renderer.asIs(element)));
    var out = new StringOutput();

    html.element(article).writeTo(out);

    assertThat(out.toString()).isEqualTo("<div class=\"occurrence occurrence-article\"></div>");
  }

  @Test
  void asIsFillsAnInnerHoleWithTheSameEId() {
    var outer = occurrence("art_1", occurrence("art_1"));
    var html =
        HTML.instead(Map.of("art_1", (element, renderer) -> out -> out.writeContent("Inner.")));
    var out = new StringOutput();

    html.asIs(outer).writeTo(out);

    assertThat(out.toString())
        .isEqualTo("<div id=\"art_1\" class=\"occurrence occurrence-article\">Inner.</div>");
  }

  @Test
  void aHoleInAHoleIsInThePiecesOfTheOuterOccurrenceAsItIs() {
    var inner = occurrence("art_1/para_1", p(t("Inner.")));
    var outer = occurrence("art_1", p(t("Outer.")), inner, p(t("After.")));
    var holes = Set.of("art_1", "art_1/para_1");

    var whole = LegalTextViews.pieces(body(outer), null, null, holes, false);
    var asIs = LegalTextViews.pieces(outer, null, null, holes, true);

    assertThat(whole).hasSize(3);
    assertThat(((LegalPiece.Hole) whole.get(1)).getOccurrence()).isSameAs(outer);
    assertThat(asIs).hasSize(3);
    assertThat(asIs.get(0)).isInstanceOf(LegalPiece.Html.class);
    assertThat(((LegalPiece.Hole) asIs.get(1)).getOccurrence()).isSameAs(inner);
    assertThat(((LegalPiece.Html) asIs.get(2)).getHtml()).contains("After.");
  }

  @Test
  void aHoleInADeletionIsDeleted() {
    var deleted = occurrence("art_2", p(t("Old.")));
    var kept = occurrence("art_3", p(t("Kept.")));
    var text = body(e("diff:del", Map.of(), deleted), kept);

    var pieces = LegalTextViews.pieces(text, null, null, Set.of("art_2", "art_3"), false);

    var holes = pieces.stream().filter(LegalPiece.Hole.class::isInstance).toList();
    assertThat(holes).hasSize(2);
    assertThat(((LegalPiece.Hole) holes.get(0)).getOccurrence()).isSameAs(deleted);
    assertThat(((LegalPiece.Hole) holes.get(0)).getDeleted()).isTrue();
    assertThat(((LegalPiece.Hole) holes.get(1)).getOccurrence()).isSameAs(kept);
    assertThat(((LegalPiece.Hole) holes.get(1)).getDeleted()).isFalse();
  }

  @Test
  void twoOccurrencesWithOneEIdAreTwoHoles() {
    var first = occurrence("anx/pnt_6.1.3", p(t("Deleted point.")));
    var second = occurrence("anx/pnt_6.1.3", p(t("Inserted point.")));

    var pieces =
        LegalTextViews.pieces(body(first, second), null, null, Set.of("anx/pnt_6.1.3"), false);

    var holes = pieces.stream().filter(LegalPiece.Hole.class::isInstance).toList();
    assertThat(holes).hasSize(2);
    assertThat(((LegalPiece.Hole) holes.get(0)).getOccurrence()).isSameAs(first);
    assertThat(((LegalPiece.Hole) holes.get(1)).getOccurrence()).isSameAs(second);
  }

  @Test
  void theMarkupOfAHoleInTheLegalTextIsText() {
    var markup = "<legal-text-hole data-hole=\"0\"></legal-text-hole>";
    var text =
        body(
            occurrence("art_1", p(t(markup))),
            e("ref", Map.of("kind", "uri", "href", markup), t(markup)));

    var pieces = LegalTextViews.pieces(text, null, null, Set.of("art_9"), false);

    assertThat(pieces).hasSize(1);
    assertThat(((LegalPiece.Html) pieces.getFirst()).getHtml())
        .isEqualTo(LegalTextViews.html(text));
  }

  @Test
  void writesWhatThePageWritesInTheHoles() {
    var inner = occurrence("art_1/para_1", p(t("Inner "), e("img", Map.of("src", "new.tif"))));
    var outer = occurrence("art_1", p(t("Outer.")), inner);
    var deleted =
        occurrence(
            "art_2",
            p(t("Old "), e("img", Map.of("src", "old.tif"))),
            occurrence("art_2/para_1", p(t("Old inner."))));
    var text =
        body(
            outer,
            e("diff:del", Map.of(), deleted),
            occurrence("art_3", p(e("diff:del", Map.of(), e("img", Map.of("src", "both.tif"))))),
            occurrence("art_3", p(t("Second art_3."))));
    var eIds = List.of("art_1", "art_1/para_1", "art_2", "art_2/para_1", "art_3");

    var composeInstead = new LinkedHashMap<String, LegalHtml.Otherwise>();
    for (var eId : eIds) {
      composeInstead.put(
          eId,
          (occurrence, html) ->
              out -> {
                out.writeContent("<section data-instead=\"" + eId + "\">");
                html.asIs(occurrence).writeTo(out);
                out.writeContent("</section>");
              });
    }

    var compose = new StringOutput();
    HTML.instead(composeInstead).element(text).writeTo(compose);
    EXPECTED.assertSame("holes", compose.toString());
    assertThat(compose.toString()).contains("/images/10/old.tif", "/images/10/both.tif");

    var composeDeleted = new StringOutput();
    HTML.instead(composeInstead).deleted().asIs(outer).writeTo(composeDeleted);
    EXPECTED.assertSame("holes-deleted", composeDeleted.toString());
  }

  private static Element text() {
    return e(
        "legalText",
        Map.of("kind", "consolidated", "xml:lang", "en"),
        body(occurrence("art_1", p(t("Words "), e("img", Map.of("src", "new.tif"))))));
  }

  private static Element body(Element... children) {
    return e("body", Map.of(), children);
  }

  private static Element occurrence(String eId, Element... children) {
    return e("occurrence", Map.of("eId", eId, "kind", "article"), children);
  }

  private static Element p(Element... children) {
    return e("p", Map.of(), children);
  }

  private static Element e(String name, Map<String, String> attributes, Element... children) {
    return new Element(name, attributes, List.of(children), "");
  }

  private static Element t(String value) {
    return e("t", Map.of("v", value));
  }
}
