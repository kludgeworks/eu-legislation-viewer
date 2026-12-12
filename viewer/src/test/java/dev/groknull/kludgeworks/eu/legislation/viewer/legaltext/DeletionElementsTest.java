// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static dev.groknull.kludgeworks.eu.legislation.viewer.site.HtmlParity.assertSameLegalText;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Decoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Encoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Compares kept deletions in the ordinary text with their JTE templates. */
class DeletionElementsTest {
  private static final LegalRenderer JTE =
      new LegalRenderer(TemplateEngine.createPrecompiled(ContentType.Html));

  /** Untagged deletions with hidden content and independently optional marker attributes. */
  static Stream<Arguments> inlineDeletions() {
    return Stream.of(
        Arguments.of(
            "words between significant spaces",
            e(
                "p",
                Map.of(),
                t("Before  "),
                e("deleted", Map.of("amendingAct", "2024/1", "modification", "deleted"), t("old")),
                t(" after"))),
        Arguments.of(
            "provision and act only",
            e("deleted", Map.of("amendingAct", "2024/1"), occurrence("art_2", t("old")))),
        Arguments.of(
            "modification only", e("deleted", Map.of("modification", "deleted"), t("old"))),
        Arguments.of("empty deletion", e("deleted", Map.of())),
        Arguments.of(
            "present but empty amendment attributes",
            e("deleted", Map.of("amendingAct", "", "modification", ""))),
        Arguments.of(
            "escaped amendment attributes",
            e("deleted", Map.of("amendingAct", "A\"<&>", "modification", "M\"<&>"))));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("inlineDeletions")
  void writesTheInlineDeletionAsJteDoes(String name, Element element) {
    assertParity(element);
  }

  @Test
  void writesTheEmptyMarkerWithoutWhitespaceOrOptionalAttributes() {
    var deletion = e("deleted", Map.of());
    assertThat(render(deletion))
        .isEqualTo(
            "<span class=\"deleted\"><text-tag role=\"button\" tabindex=\"0\" class=\"tag\">"
                + "</text-tag></span>");
    assertThat(jte(deletion))
        .isEqualTo(
            "<span class=\"deleted\"><text-tag class=\"tag\" role=\"button\" tabindex=\"0\">"
                + "</text-tag></span>");
  }

  /** Deleted notes as children of footnotes, with sibling order and an empty collection. */
  static Stream<Arguments> deletedFootnotes() {
    return Stream.of(
        Arguments.of("empty", e("footnotes", Map.of(), e("deleted", Map.of()))),
        Arguments.of(
            "notes and significant spaces",
            e(
                "footnotes",
                Map.of(),
                note("kept", "1", "Live note."),
                e(
                    "deleted",
                    Map.of("amendingAct", "2024/1", "modification", "deleted"),
                    note("old_1", "2", " First note. "),
                    note("old_2", "3", "Second note.")))),
        Arguments.of(
            "a tag of the deletion beside a note",
            e(
                "footnotes",
                Map.of(),
                note("kept", "1", "Live note."),
                e(
                    "deleted",
                    Map.of("amendingAct", "2024/1", "modification", "deleted"),
                    e("tag", Map.of("amendingAct", "32024R0001", "modification", "deleted")),
                    note("old_1", "2", "First note.")))));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("deletedFootnotes")
  void writesDeletedFootnotesAsJteDoes(String name, Element element) {
    assertParity(element);
  }

  /** The formatter keeps the outermost identified occurrences in document order. */
  static Stream<Arguments> occurrenceIds() {
    return Stream.of(
        Arguments.of(
            "nested occurrences",
            e("deleted", Map.of(), occurrence("art_2", occurrence("art_2/para_1"))),
            "art_2"),
        Arguments.of(
            "siblings in source order, including under an occurrence without an ID",
            e(
                "deleted",
                Map.of(),
                occurrence("art_9"),
                e("content", Map.of(), e("occurrence", Map.of(), occurrence("art_2"))),
                occurrence("art_1")),
            "art_9 art_2 art_1"),
        Arguments.of("words alone", e("deleted", Map.of(), t("old words")), ""));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("occurrenceIds")
  void namesTheOutermostDeletedOccurrences(String name, Element deletion, String expected) {
    var children = new ArrayList<Element>();
    children.add(e("tag", Map.of()));
    children.addAll(deletion.children());
    var tagged = new Element(deletion.name(), deletion.attributes(), children, deletion.text());

    var html = render(tagged);

    if (expected.isEmpty()) {
      assertThat(html).doesNotContain("data-deleted");
    } else {
      assertThat(html).contains("data-deleted=\"" + expected + "\"");
    }
    assertSameLegalText(html, jte(tagged));
  }

  @Test
  void writesTheDeletionsOfTheConverterSamplesAsJteDoes() {
    var compared = new ArrayList<SampleDeletion>();
    LegalTexts.samples()
        .forEach(sample -> {
          var text = Decoder.element(Encoder.encode(LegalTexts.sample(sample)));
          var deletions = new ArrayList<SampleDeletion>();
          collectDeletions(text, deletions);
          for (int i = 0; i < deletions.size(); i++) {
            var deletion = deletions.get(i);
            var name = sample + " deletion " + (i + 1) + " (" + deletion.parent() + ")";
            var element = deletion.inContext();
            var compose = render(element);
            assertDoesNotThrow(() -> assertSameLegalText(compose, jte(element)), name);
            compared.add(deletion);
          }
        });
    assertThat(compared).anyMatch(deletion -> deletion.parent().equals("footnotes"));
    assertThat(compared).anyMatch(deletion -> !deletion.parent().equals("footnotes"));
    // 541 when this was written: each deletion of the samples, none left out
    assertThat(compared).hasSizeGreaterThan(500);
  }

  /** Finds deletions in document order, retaining the parent used for template dispatch. */
  private static void collectDeletions(Element parent, List<SampleDeletion> deletions) {
    for (var child : parent.children()) {
      if (child.name().equals("deleted")) {
        deletions.add(new SampleDeletion(parent.name(), child));
      }
      collectDeletions(child, deletions);
    }
  }

  /** A deletion with the element name needed to select its template. */
  private record SampleDeletion(String parent, Element element) {
    /** Supplies a footnotes parent when the deletion uses its parent-specific template. */
    Element inContext() {
      return parent.equals("footnotes") ? e(parent, Map.of(), element) : element;
    }
  }

  /** Compares the two fragments inside a container that preserves edge whitespace. */
  private static void assertParity(Element element) {
    assertSameLegalText("<div>" + render(element) + "</div>", "<div>" + jte(element) + "</div>");
  }

  /** Renders the element through the Compose entry point. */
  private static String render(Element element) {
    return LegalTextFixtures.legalText(element);
  }

  /** Renders the same input through the unchanged JTE renderer. */
  private static String jte(Element element) {
    var out = new StringOutput();
    JTE.element(element).writeTo(out);
    return out.toString();
  }

  /** Creates a footnote with its reference target and marker. */
  private static Element note(String id, String marker, String text) {
    return e("footnote", Map.of("eId", id, "marker", marker), t(text));
  }

  /** Creates an occurrence with the given identifier. */
  private static Element occurrence(String id, Element... children) {
    return e("occurrence", Map.of("eId", id), children);
  }

  /** Creates a legal-text element. */
  private static Element e(String name, Map<String, String> attributes, Element... children) {
    return new Element(name, attributes, List.of(children), "");
  }

  /** Creates a text node whose whitespace is kept as given. */
  private static Element t(String value) {
    return e("t", Map.of("v", value));
  }
}
