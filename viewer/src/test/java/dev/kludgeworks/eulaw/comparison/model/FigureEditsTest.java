// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.comparison.model.BuiltTexts.descendants;
import static org.assertj.core.api.Assertions.assertThat;

import dev.kludgeworks.eulaw.comparison.ComparisonServices;
import dev.kludgeworks.eulaw.comparison.model.Occurrences.Occurrence;
import dev.kludgeworks.eulaw.content.AttributeName;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.ElementName;
import dev.kludgeworks.eulaw.content.Elements;
import dev.kludgeworks.eulaw.content.Mark;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;

/**
 * Tests that replaced, inserted, and deleted images show old and new figures rather than a pixel
 * diff.
 */
class FigureEditsTest {
  private static final Edits EDITS = ComparisonServices.get(Edits.class);

  @Test
  void replacedFigureInOccurrenceEmitsOldInDelAndNewInIns() {
    var before = occurrence(figure("old.tif", "Diagram"));
    var after = occurrence(figure("new.tif", "Diagram"));

    var edited = EDITS.occurrence(before, after);

    assertThat(edited).isNotNull();
    var rendered = edited.blocks().of(after.blocks());
    assertThat(rendered).hasSize(2);
    assertThat(rendered.getFirst().name()).isEqualTo(Mark.DEL);
    assertThat(rendered.getFirst().children().getFirst().attribute(AttributeName.SRC))
        .isEqualTo("old.tif");
    assertThat(rendered.get(1).name()).isEqualTo(Mark.INS);
    assertThat(rendered.get(1).children().getFirst().attribute(AttributeName.SRC))
        .isEqualTo("new.tif");
  }

  @Test
  void replacedFigureWithChangedCaptionInQuotationDoesNotDropOrDuplicateCaption() {
    var before =
        Elements.element("quotedStructure", Map.of(), List.of(figure("old.tif", "Diagram 1")), "");
    var after =
        Elements.element("quotedStructure", Map.of(), List.of(figure("new.tif", "Diagram 2")), "");

    var edited = EDITS.compared(before, after).element();

    assertThat(edited.children()).hasSize(2);
    assertThat(edited.children().getFirst().name()).isEqualTo(Mark.DEL);
    assertThat(edited.children().getFirst().children()).hasSize(1);
    var delFigure = edited.children().getFirst().children().getFirst();
    assertThat(delFigure.attribute(AttributeName.SRC)).isEqualTo("old.tif");
    assertThat(BuiltTexts.said(delFigure)).contains("Diagram 1");
    assertThat(
            descendants(delFigure).stream()
                .filter(el -> el.name() == ElementName.CAPTION)
                .map(BuiltTexts::said))
        .containsExactly("Diagram 1");
    assertThat(edited.children().get(1).name()).isEqualTo(Mark.INS);
    assertThat(edited.children().get(1).children()).hasSize(1);
    var insFigure = edited.children().get(1).children().getFirst();
    assertThat(insFigure.attribute(AttributeName.SRC)).isEqualTo("new.tif");
    assertThat(
            descendants(insFigure).stream()
                .filter(el -> el.name() == ElementName.CAPTION)
                .map(BuiltTexts::said))
        .containsExactly("Diagram 2");
  }

  @Test
  void figureTokenInMixedBlocksCountsFromRule() {
    var before = figureWithDescription("old.tif", "Old diagram", "Three deleted words");
    var after = figure("new.tif", "New diagram");

    // Differing block names bypass block-with-a-figure-compares-by-its-pieces so Edits.compared
    // runs Edits.words with a figure token.
    var inParagraph =
        EDITS.compared(
            Elements.element("p", Map.of(), List.of(before), ""),
            Elements.element("content", Map.of(), List.of(after), ""));
    assertThat(inParagraph.deleted()).isEqualTo(6);
    assertThat(inParagraph.inserted()).isEqualTo(3);
  }

  @Test
  void figureWithoutFileCountsOnlyCaptionWordsEvenWhenCaptionStartsWithImageMarker() {
    var figureWithoutSrc =
        Elements.element(
            "figure",
            Map.of(),
            List.of(
                Elements.element(
                    "caption",
                    Map.of(),
                    List.of(
                        Elements.element(
                            "p",
                            Map.of(),
                            List.of(
                                Elements.element(
                                    "t", Map.of("v", "[image x] One two"), List.of(), "")),
                            "")),
                    "")),
            "");
    assertThat(EDITS.whole(figureWithoutSrc, Mark.INS).inserted()).isEqualTo(4);
  }

  @Test
  void figureWithChangedCaptionInQuotationEditsOnlyCaptionWords() {
    var before =
        Elements.element("quotedStructure", Map.of(), List.of(figure("same.tif", "Diagram 1")), "");
    var after =
        Elements.element("quotedStructure", Map.of(), List.of(figure("same.tif", "Diagram 2")), "");

    var edited = EDITS.compared(before, after).element();

    assertThat(edited.children()).hasSize(1);
    var figure = edited.children().getFirst();
    assertThat(figure.name()).isEqualTo(ElementName.FIGURE);
    assertThat(figure.attribute(AttributeName.SRC)).isEqualTo("same.tif");
    var dels = descendants(figure).stream().filter(el -> el.name() == Mark.DEL).toList();
    var inss = descendants(figure).stream().filter(el -> el.name() == Mark.INS).toList();
    assertThat(dels).hasSize(1);
    assertThat(inss).hasSize(1);
    assertThat(dels.getFirst().children().getFirst().attribute(AttributeName.V)).isEqualTo("1");
    assertThat(inss.getFirst().children().getFirst().attribute(AttributeName.V)).isEqualTo("2");
  }

  private static Occurrence occurrence(Element block) {
    var occ =
        Elements.element(
            "occurrence", Map.of("eId", "art_1", "kind", "article"), List.of(block), "");
    var root =
        Elements.element("legalText", Map.of("kind", "act", "xml:lang", "en"), List.of(occ), "");
    return Objects.requireNonNull(Comparing.occurrences(root).byEId().get("art_1"));
  }

  private static Element figure(String src, String captionText) {
    return Elements.element(
        "figure",
        Map.of("src", src, "content", "techDesign"),
        List.of(section("caption", captionText)),
        "");
  }

  private static Element figureWithDescription(
      String src, String captionText, String descriptionText) {
    return Elements.element(
        "figure",
        Map.of("src", src, "content", "techDesign"),
        List.of(section("caption", captionText), section("description", descriptionText)),
        "");
  }

  private static Element section(String name, String text) {
    return Elements.element(
        name,
        Map.of(),
        List.of(
            Elements.element(
                "p",
                Map.of(),
                List.of(Elements.element("t", Map.of("v", text), List.of(), "")),
                "")),
        "");
  }
}
