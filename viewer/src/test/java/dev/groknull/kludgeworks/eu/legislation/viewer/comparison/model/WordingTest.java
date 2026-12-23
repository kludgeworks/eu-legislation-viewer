// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.MARCH;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.block;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.descendants;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.formula;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.only;
import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Tests {@link Wording}: what a block says, as a comparison reads it. The rule
 * form-of-apostrophes-and-quotes (what-counts-as-a-difference.feature) has examples of a form blank
 * alone and at the end of a table cell. These tests cover a blank inside a field, and an ellipsis
 * joined to a word, which is not a blank. The rule formula-is-one-piece has an example of an
 * inserted formula. A test here covers a changed formula. Two tests cover the elements that give no
 * token of their own rule: a MathML leaf outside a formula, and a quote.
 */
class WordingTest {
  private static final Wording WORDING = RuleBooks.comparison(Wording.class);
  private static final Edits EDITS = RuleBooks.comparison(Edits.class);

  @Test
  void readsAFormBlankInsideAFieldThatOnlyOneTextPrintsAsNoChange() {
    // As point 2.17.1 of Appendix 3 to Annex I to 692/2008, of 1 January 2016.
    assertThat(WORDING.matched(block("p", "Mass in running order: … kg")))
        .isEqualTo(WORDING.matched(block("p", "Mass in running order: kg")));
  }

  @Test
  void readsAnEllipsisJoinedToAWordAsAChange() {
    assertThat(WORDING.matched(block("p", "as set out in Annex…")))
        .isNotEqualTo(WORDING.matched(block("p", "as set out in Annex")));
  }

  @Test
  void showsAChangedFormulaWholeAsDeletedThenInserted() {
    var from = formula("1");
    assertThat(WORDING.tokens(from)).last().isEqualTo(WORDING.joined(only(from, "math")));

    var p = EDITS.compared(from, formula("2")).element();
    assertThat(p.children()).extracting(Element::name).containsExactly("t", "diff:del", "diff:ins");
    assertThat(p.children().get(1).children()).extracting(Element::name).containsExactly("math");
    assertThat(p.children().get(2).children()).extracting(Element::name).containsExactly("math");
  }

  /** Constructed: no sample text has a MathML leaf outside a formula. */
  @Test
  void readsAMathMlLeafOutsideAFormulaAsOneTokenWithoutEdits() {
    var from = leaf("x");

    assertThat(WORDING.tokens(from)).containsExactly("where", " ", "x");
    var p = EDITS.compared(from, leaf("y")).element();
    assertThat(p.children()).extracting(Element::name).containsExactly("t", "diff:del", "mi");
    assertThat(p.children().getLast().text()).isEqualTo("y");
  }

  @Test
  void readsTheQuotationMarksOfAQuoteAsTokens() {
    // Point 1.2.4.1(c) of the annex to 2015/1998, text of 22 March 2026: "the word ‘crew’".
    var point =
        descendants(MARCH).stream()
            .filter(element -> "anx/pnt_1.2.4.1/pnt_c".equals(element.attribute("eId")))
            .findFirst()
            .orElseThrow();
    var quote =
        descendants(point).stream()
            .filter(element -> element.name().equals("quote"))
            .findFirst()
            .orElseThrow();

    assertThat(WORDING.tokens(quote)).containsExactly("‘", "crew", "’");
    assertThat(WORDING.joined(quote)).isEqualTo("‘crew’");
  }

  /** Returns a block whose last element is the MathML leaf {@code mi} that says {@code symbol}. */
  private static Element leaf(String symbol) {
    return new Element(
        "p",
        Map.of(),
        List.of(
            new Element("t", Map.of("v", "where "), List.of(), ""),
            new Element("mi", Map.of(), List.of(), symbol)),
        "");
  }
}
