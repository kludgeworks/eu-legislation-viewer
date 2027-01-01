// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.comparison.model.BuiltTexts.MARCH;
import static dev.kludgeworks.eulaw.comparison.model.BuiltTexts.block;
import static dev.kludgeworks.eulaw.comparison.model.BuiltTexts.descendants;
import static org.assertj.core.api.Assertions.assertThat;

import dev.kludgeworks.eulaw.comparison.ComparisonServices;
import dev.kludgeworks.eulaw.content.AttributeName;
import dev.kludgeworks.eulaw.content.ElementName;
import org.junit.jupiter.api.Test;

/**
 * Tests {@link Wording}: what a block says, as a comparison reads it. The rule
 * form-of-apostrophes-and-quotes (what-counts-as-a-difference.feature) has examples of form blanks.
 * A test here covers an ellipsis joined to a word, which is not a blank. A test covers a quote,
 * which gives no token of its own rule.
 */
class WordingTest {
  private static final Wording WORDING = ComparisonServices.get(Wording.class);

  @Test
  void readsAnEllipsisJoinedToAWordAsAChange() {
    assertThat(WORDING.matched(block("p", "as set out in Annex…")))
        .isNotEqualTo(WORDING.matched(block("p", "as set out in Annex")));
  }

  @Test
  void readsTheQuotationMarksOfAQuoteAsTokens() {
    // Point 1.2.4.1(c) of the annex to 2015/1998, text of 22 March 2026: "the word ‘crew’".
    var point =
        descendants(MARCH).stream()
            .filter(
                element -> "anx/pnt_1.2.4.1/pnt_c".equals(element.attribute(AttributeName.E_ID)))
            .findFirst()
            .orElseThrow();
    var quote =
        descendants(point).stream()
            .filter(element -> element.name() == ElementName.QUOTE)
            .findFirst()
            .orElseThrow();

    assertThat(WORDING.tokens(quote)).containsExactly("‘", "crew", "’");
    assertThat(WORDING.joined(quote)).isEqualTo("‘crew’");
  }
}
