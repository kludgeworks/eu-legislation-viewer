// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

/**
 * Tests the legal text with the changes of an act in position, one side of a change, and the
 * addresses that the legal text writes (LegalTextApi.kt).
 */
class LegalTextWithChangesTest {
  private static final ImageBindings COMPARED =
      new ImageBindings(
          new ImageBinding(new TextId(20), Set.of("new.tif"), "v1"),
          new ImageBinding(new TextId(10), Set.of("old.tif"), "v1"));

  @Test
  void aNumberedChangeStartsWithItsSignAndItsAnchor() {
    var changed =
        occurrence(
            Map.of("eId", "art_2", "kind", "article", "change", "3", "changeKind", "replaced"),
            p("New words."));

    var doc = withChanges(text(changed), Set.of());

    var occurrence = Objects.requireNonNull(doc.selectFirst("#art_2"));
    assertThat(occurrence.classNames()).contains("occurrence", "change", "change-replaced");
    var first = Objects.requireNonNull(occurrence.firstElementChild());
    assertThat(first.id()).isEqualTo("change-3");
    assertThat(first.classNames()).containsExactly("change-sign");
    assertThat(first.select("span.sign").text()).isEqualTo("3");
  }

  @Test
  void aRemovedProvisionHasTheImagesOfTheEarlierTextAndNoEId() {
    var inner = occurrence(Map.of("eId", "art_3__para_1", "kind", "paragraph"), p("Old words."));
    var removed =
        occurrence(
            Map.of("eId", "art_3", "kind", "article", "diff:earlier", "true"),
            img("old.tif"),
            inner);

    var doc = withChanges(text(img("new.tif"), removed), Set.of());

    var shown = Objects.requireNonNull(doc.selectFirst(".occurrence.removed"));
    assertThat(shown.select("img.img").eachAttr("src")).containsExactly("/images/10/old.tif?v=v1");
    assertThat(doc.select(".legal-text > img.img").eachAttr("src"))
        .containsExactly("/images/20/new.tif?v=v1");
    assertThat(doc.select("[id]")).isEmpty();
    assertThat(shown.text()).isEqualTo("Old words.");
  }

  @Test
  void theHistoryControlTakesThePlaceOfTheFirstTagOfAProvision() {
    var tagged = occurrence(Map.of("eId", "art_1", "kind", "article"), tag(), tag(), p("Words."));
    var other = occurrence(Map.of("eId", "art_4", "kind", "article"), tag(), p("Words."));

    var doc = withChanges(text(tagged, other), Set.of("art_1"));

    assertThat(doc.select("#art_1 > button.history").text()).isEqualTo("art_1");
    assertThat(doc.select("#art_1 > text-tag")).hasSize(1);
    assertThat(doc.select("#art_4 > button.history")).isEmpty();
    assertThat(doc.select("text-tag[role], text-tag[tabindex]")).isEmpty();
    var alone = Jsoup.parse(LegalTextApi.legalHtml(List.of(text(other)), COMPARED, false));
    assertThat(alone.select("#art_4 > text-tag[role=button][tabindex=0]")).hasSize(1);
  }

  @Test
  void aCopiedFootnoteHasTheAnchorAndTheLinkOfItsCopy() {
    var note =
        new Element(
            "footnote",
            Map.of("eId", "fn_1", "marker", "1", "diff:note-id", "fn_1-copy"),
            List.of(p("A note.")),
            "");
    var ref =
        new Element(
            "footnoteRef",
            Map.of("marker", "1", "href", "#fn_1", "diff:note-href", "#fn_1-copy"),
            List.of(),
            "");
    var copied =
        occurrence(
            Map.of("eId", "art_5", "kind", "article", "diff:notes", "true"),
            new Element("p", Map.of(), List.of(t("Words"), ref), ""),
            note);

    var doc = withChanges(text(copied), Set.of());

    assertThat(doc.select("#art_5")).isEmpty();
    assertThat(doc.select("div.footnote").eachAttr("id")).containsExactly("fn_1-copy");
    assertThat(doc.select("a.footnote-ref").eachAttr("href")).containsExactly("#fn_1-copy");
  }

  @Test
  void anExcerptHasTheImagesOfItsTextAndNoEIdAndNoControl() {
    var side = occurrence(Map.of("eId", "art_1", "kind", "article"), tag(), img("old.tif"));

    var doc = Jsoup.parse(LegalTextComponents.excerptHtml(side, COMPARED.getDeleted()));

    assertThat(doc.select("img.img").eachAttr("src")).containsExactly("/images/10/old.tif?v=v1");
    assertThat(doc.select("[id]")).isEmpty();
    assertThat(doc.select("text-tag")).hasSize(1);
    assertThat(doc.select("text-tag[role], text-tag[tabindex]")).isEmpty();
  }

  @Test
  void aLinkKeepsOnlyAnAddressWithAPermittedScheme() {
    var refused = ref("javascript:alert(1)", "Refused");
    var urn = ref("urn:lex:eu:council:regulation", "Kept");
    var paragraph = new Element("p", Map.of(), List.of(refused, urn), "");

    var doc = Jsoup.parse(LegalTextApi.legalHtml(List.of(text(paragraph)), COMPARED, false));

    var links = doc.select("a.ref");
    assertThat(links.eachText()).containsExactly("Refused", "Kept");
    assertThat(links.getFirst().hasAttr("href")).isFalse();
    assertThat(links.get(1).attr("href")).isEqualTo("urn:lex:eu:council:regulation");
  }

  private static Document withChanges(Element text, Set<String> history) {
    return Jsoup.parse(LegalTextComponents.withChangesHtml(text, COMPARED, history));
  }

  private static Element occurrence(Map<String, String> attributes, Element... children) {
    return new Element("occurrence", attributes, List.of(children), "");
  }

  private static Element ref(String href, String words) {
    return new Element("ref", Map.of("href", href, "kind", "external"), List.of(t(words)), "");
  }

  private static Element tag() {
    return new Element("tag", Map.of("amendingAct", "32020R0001"), List.of(), "");
  }

  private static Element p(String words) {
    return new Element("p", Map.of(), List.of(t(words)), "");
  }

  private static Element img(String src) {
    return new Element("img", Map.of("src", src), List.of(), "");
  }

  private static Element t(String words) {
    return new Element("t", Map.of("v", words), List.of(), "");
  }

  private static Element text(Element... children) {
    return new Element(
        "legalText", Map.of("kind", "consolidated", "xml:lang", "en"), List.of(children), "");
  }
}
