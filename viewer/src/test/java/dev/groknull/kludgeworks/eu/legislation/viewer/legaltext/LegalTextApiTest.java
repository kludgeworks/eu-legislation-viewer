// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Decoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Encoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import gg.jte.output.StringOutput;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Tests the interface of the legal text for a Kotlin caller (LegalTextApi.kt). */
class LegalTextApiTest {
  private static final ImageBindings COMPARED = compared("new.tif", "old.tif");

  @Test
  void anOccurrenceInInsteadIsWrittenByItsEntryThatWritesItAsItIs() {
    var calls = new AtomicInteger();

    var doc =
        Jsoup.parse(
            LegalTextComponents.hookedHtml(
                text(article()), LegalImages.none(), Set.of("art_1"), calls::incrementAndGet));

    assertThat(calls.get()).isEqualTo(1);
    assertThat(doc.select(".legal-text > .hooked > #art_1 span.img[data-src='old.tif']"))
        .hasSize(1);
    assertThat(doc.select("#art_1")).hasSize(1);
  }

  @Test
  void anOccurrenceInInsteadInDeletedWordsHasTheImagesOfTheEarlierText() {
    var block = text(img("new.tif"), new Element("diff:del", Map.of(), List.of(article()), ""));
    var calls = new AtomicInteger();

    var doc =
        Jsoup.parse(
            LegalTextComponents.hookedHtml(
                block, COMPARED, Set.of("art_1"), calls::incrementAndGet));

    assertThat(calls.get()).isEqualTo(1);
    assertThat(doc.select("del.diff > .hooked > #art_1 img.img").eachAttr("src"))
        .containsExactly("/images/10/old.tif?v=v1");
    assertThat(doc.select(".legal-text > img.img").eachAttr("src"))
        .containsExactly("/images/20/new.tif?v=v1");

    var exchangedDoc =
        Jsoup.parse(
            LegalTextComponents.hookedHtml(
                block, compared("old.tif", "new.tif"), Set.of("art_1"), calls::incrementAndGet));

    assertThat(calls.get()).isEqualTo(2);
    assertThat(exchangedDoc.select(".hooked > #art_1 span.img[data-src='old.tif']")).hasSize(1);
    assertThat(exchangedDoc.select(".hooked img")).isEmpty();
  }

  @Test
  void onDeletedSideTheLegalTextHasTheImagesOfTheEarlierText() {
    var block = text(img("old.tif"));

    var deleted = Jsoup.parse(LegalTextApi.legalHtml(List.of(block), COMPARED, true));
    var current = Jsoup.parse(LegalTextApi.legalHtml(List.of(block), COMPARED, false));

    assertThat(deleted.select("img.img").eachAttr("src"))
        .containsExactly("/images/10/old.tif?v=v1");
    assertThat(current.select("img")).isEmpty();
    assertThat(current.select("span.img[data-src='old.tif']")).hasSize(1);
  }

  @ParameterizedTest
  @MethodSource("dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts#samples")
  void legalHtmlWritesWhatTheRendererWrites(String sample) {
    var text = Decoder.element(Encoder.encode(LegalTexts.sample(sample)));
    var out = new StringOutput();
    new LegalRenderer().element(text).writeTo(out);

    assertThat(LegalTextApi.legalHtml(List.of(text), LegalImages.none(), false))
        .isEqualTo(out.toString());
  }

  private static ImageBindings compared(String after, String before) {
    return new ImageBindings(
        new ImageBinding(new TextId(20), Set.of(after), "v1"),
        new ImageBinding(new TextId(10), Set.of(before), "v1"));
  }

  private static Element article() {
    return new Element(
        "occurrence", Map.of("eId", "art_1", "kind", "article"), List.of(img("old.tif")), "");
  }

  private static Element img(String src) {
    return new Element("img", Map.of("src", src), List.of(), "");
  }

  private static Element text(Element... children) {
    return new Element(
        "legalText", Map.of("kind", "consolidated", "xml:lang", "en"), List.of(children), "");
  }
}
