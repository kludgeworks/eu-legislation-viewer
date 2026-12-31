// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext;

import static org.assertj.core.api.Assertions.assertThat;

import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.Elements;
import dev.kludgeworks.eulaw.content.TextId;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

/**
 * Tests image URLs, alternative text, fallback placeholders, and comparison sides in the Kotlin
 * legal text (LegalTextApi.kt).
 */
class LegalTextImageTest {
  @Test
  void rendersFigureAndInlineImgWhenRegisteredAndFallsBackWhenMissing() {
    var container = legalTextWithFigureAndInlineImages();
    var text =
        new ImageBinding(new TextId(42), Set.of("L_2009330EN.01008102.tif", "sym_1.tif"), "v1");
    var doc =
        Jsoup.parse(
            LegalTextApi.legalHtml(List.of(container), new ImageBindings(text, text), false));

    var img = Objects.requireNonNull(doc.selectFirst("figure.figure img"));
    assertThat(doc.selectFirst("figure.figure a.figure-link")).isNull();
    assertThat(img.attr("src")).isEqualTo("/images/42/L_2009330EN.01008102.tif?v=v1");
    assertThat(img.attr("alt")).isEmpty();
    assertThat(img.attr("data-says-alt")).isEqualTo("image.form");
    var caption = Objects.requireNonNull(doc.selectFirst("figure.figure figcaption"));
    assertThat(caption.text()).isEqualTo("Form 1");

    var fallbackFigure =
        Objects.requireNonNull(doc.selectFirst("figure[data-src='unregistered.tif']"));
    assertThat(fallbackFigure.selectFirst("img")).isNull();

    var inlineImg = Objects.requireNonNull(doc.selectFirst("p img.img"));
    assertThat(inlineImg.attr("src")).isEqualTo("/images/42/sym_1.tif?v=v1");
    assertThat(inlineImg.attr("alt")).isEmpty();
    assertThat(inlineImg.attr("data-says-alt")).isEqualTo("image.character");
    assertThat(doc.selectFirst("p span.img[data-src='missing.tif']")).isNotNull();
  }

  @Test
  void resolvesDeletedImagesAgainstBeforeTextAndInsertedImagesAgainstAfterText() {
    var block = legalTextWithADeletedAndAnInsertedFigure();
    var images =
        new ImageBindings(
            new ImageBinding(new TextId(20), Set.of("new.tif"), "v1"),
            new ImageBinding(new TextId(10), Set.of("old.tif"), "v1"));
    var doc = Jsoup.parse(LegalTextApi.legalHtml(List.of(block), images, false));

    var oldImg = Objects.requireNonNull(doc.selectFirst("del.diff figure.figure img"));
    assertThat(oldImg.attr("src")).isEqualTo("/images/10/old.tif?v=v1");
    assertThat(oldImg.attr("alt")).isEmpty();
    assertThat(oldImg.attr("data-says-alt")).isEqualTo("image.figure");
    var newImg = Objects.requireNonNull(doc.selectFirst("ins.diff figure.figure img"));
    assertThat(newImg.attr("src")).isEqualTo("/images/20/new.tif?v=v1");
    assertThat(newImg.attr("alt")).isEmpty();
    assertThat(newImg.attr("data-says-alt")).isEqualTo("image.techDesign");
  }

  private static Element legalTextWithFigureAndInlineImages() {
    var registeredFigure =
        Elements.element(
            "figure",
            Map.of("src", "L_2009330EN.01008102.tif", "content", "form"),
            List.of(
                Elements.element(
                    "caption",
                    Map.of(),
                    List.of(Elements.element("p", Map.of(), List.of(t("Form 1")), "")),
                    "")),
            "");
    var unregisteredFigure =
        Elements.element(
            "figure", Map.of("src", "unregistered.tif", "content", "other"), List.of(), "");
    var inline =
        Elements.element(
            "p",
            Map.of(),
            List.of(
                Elements.element(
                    "img", Map.of("src", "sym_1.tif", "content", "character"), List.of(), ""),
                Elements.element(
                    "img", Map.of("src", "missing.tif", "content", "other"), List.of(), "")),
            "");
    return Elements.element(
        "legalText",
        Map.of("kind", "act", "xml:lang", "en"),
        List.of(registeredFigure, unregisteredFigure, inline),
        "");
  }

  private static Element legalTextWithADeletedAndAnInsertedFigure() {
    var oldFigure =
        Elements.element("figure", Map.of("src", "old.tif", "content", "other"), List.of(), "");
    var newFigure =
        Elements.element(
            "figure", Map.of("src", "new.tif", "content", "techDesign"), List.of(), "");
    var del = Elements.element("diff:del", Map.of(), List.of(oldFigure), "");
    var ins = Elements.element("diff:ins", Map.of(), List.of(newFigure), "");
    return Elements.element(
        "legalText", Map.of("kind", "consolidated", "xml:lang", "en"), List.of(del, ins), "");
  }

  private static Element t(String v) {
    return Elements.element("t", Map.of("v", v), List.of(), "");
  }
}
