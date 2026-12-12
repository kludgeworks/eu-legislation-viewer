// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ComposeViews;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

/**
 * Checks the Kotlin views of the legal text with their fixtures: each component has a fixture, and
 * each word of a fixture comes from the bundle ({@link ComposeViews}). The text of a legal text is
 * data: a fixture takes an {@link Element}, and its strings are data, as a view's are.
 */
@NullMarked
class ComposeViewsTest {
  private static final Element PARAGRAPH =
      e(
          "p",
          Map.of(),
          t("In Article 3 "),
          e("emphasis", Map.of("kind", "italic"), t("shall")),
          t(" apply, see "),
          e(
              "ref",
              Map.of("kind", "uri", "href", "https://eur-lex.europa.eu/eli/reg/2024/1/oj"),
              t("Regulation (EU) 2024/1")),
          e("eol", Map.of()),
          t("next line"));

  private static final Element FORMULA =
      e(
          "math",
          Map.of(),
          e(
              "m:math",
              Map.of("display", "block"),
              new Element("m:mi", Map.of(), List.of(), "xy"),
              new Element("m:mo", Map.of(), List.of(), "+"),
              new Element("m:mn", Map.of(), List.of(), "12")));

  /** A titled occurrence with a table, row group, cell and linked table footnote. */
  private static final Element TABLE_OCCURRENCE =
      e(
          "occurrence",
          Map.of("kind", "annex", "rank", "1"),
          e("num", Map.of(), t("1.")),
          e(
              "table",
              Map.of(),
              e(
                  "rowGroup",
                  Map.of("columns", "1"),
                  e("num", Map.of(), t("2.")),
                  e(
                      "tr",
                      Map.of(),
                      e(
                          "td",
                          Map.of(),
                          t("3"),
                          e("footnoteRef", Map.of("href", "#note_1", "marker", "1"))))),
              e(
                  "footnotes",
                  Map.of(),
                  e("footnote", Map.of("eId", "note_1", "marker", "1"), t("4.")))));

  private static final ComposeViews VIEWS =
      ComposeViews.of(
          ComposeViewsTest.class,
          PARAGRAPH,
          FORMULA,
          e("body", Map.of(), PARAGRAPH),
          TABLE_OCCURRENCE,
          e("legalText", Map.of("kind", "consolidated", "xml:lang", "en"), PARAGRAPH),
          new JournalHeader(
              "1.8.2024", "EN", "Official Journal of the European Union", "L series 2024/2181"),
          e(
              "body",
              Map.of(),
              e(
                  "list",
                  Map.of("kind", "none", "separator", ":"),
                  e("occurrence", Map.of("kind", "definition"), e("tag", Map.of()), PARAGRAPH))),
          e(
              "p",
              Map.of(),
              e("quote", Map.of(), e("number", Map.of("v", "6000"))),
              e("img", Map.of())),
          e("figure", Map.of()),
          e("deleted", Map.of("amendingAct", "2024/1", "modification", "deleted"), PARAGRAPH),
          e("footnotes", Map.of(), e("deleted", Map.of())),
          e("p", Map.of(), e("diff:del", Map.of(), t("old words"))),
          e(
              "occurrence",
              Map.of(
                  "kind", "point", "change", "1", "changeKind", "deleted", "diff:earlier", "true"),
              e("p", Map.of(), e("diff:del", Map.of(), t("old words")))),
          new ArrayList<Integer>());

  private static Element e(String name, Map<String, String> attributes, Element... children) {
    return new Element(name, attributes, List.of(children), "");
  }

  private static Element t(String value) {
    return e("t", Map.of("v", value));
  }

  @Test
  void eachComponentHasAFixture() {
    assertThat(VIEWS.componentsWithoutFixture()).as("components that no fixture renders").isEmpty();
  }

  @Test
  void eachWordOfAFixtureIsFromTheBundle() {
    assertThat(VIEWS.wordsNotFromTheBundle()).as("words that a view writes as a literal").isEmpty();
  }
}
