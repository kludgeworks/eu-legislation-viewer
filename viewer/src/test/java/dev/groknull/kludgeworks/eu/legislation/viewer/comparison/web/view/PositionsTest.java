// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Tests how {@link Positions} names occurrences without a number, as the Joint Practical Guide
 * does.
 */
class PositionsTest {

  @Test
  void spellsOutTheirPositionsInAFold() {
    assertThat(spelled(List.of(sub("art_3/par_1/sub_1")))).contains("First subparagraph");
    assertThat(spelled(List.of(sub("art_3/par_1/sub_1"), sub("art_3/par_1/sub_2"))))
        .contains("First and second subparagraphs");
    assertThat(
            spelled(
                List.of(
                    new Sibling("anx/pnt_1/idt_2", "indent", "—"),
                    new Sibling("anx/pnt_1/idt_3", "indent", "—"),
                    new Sibling("anx/pnt_1/idt_4", "indent", "—"))))
        .contains("Second to fourth indents");
  }

  @Test
  void writesAPositionPastTheTwentiethInFigures() {
    assertThat(
            spelled(
                List.of(sub("art_3/par_1/sub_21"), sub("art_3/par_1/sub_22"), sub("art_3/sub_23"))))
        .contains("21st to 23rd subparagraphs");
  }

  @Test
  void leavesOccurrencesWithoutAPositionOrOfMixedKindsToBeCounted() {
    assertThat(spelled(List.of(new Sibling("indent_—", "indent", "—")))).isEmpty();
    assertThat(spelled(List.of(sub("art_3/sub_1"), new Sibling("art_3/idt_1", "indent", ""))))
        .isEmpty();
  }

  @Test
  void namesAnOutlineRowShortWithItsArticle() {
    assertThat(row("art_9/sub_2", "subparagraph")).contains("Art. 9, 2nd subpara.");
    assertThat(row("art_3/par_1/sub_2", "subparagraph")).contains("Art. 3(1), 2nd subpara.");
    assertThat(row("art_2/unp_1", "paragraph")).contains("Art. 2, 1st para.");
    assertThat(row("anx/pnt_1/idt_3", "indent")).contains("3rd indent");
    assertThat(row("anx/pnt_1/idt_12", "indent")).contains("12th indent");
    assertThat(row("pbl", "preamble")).isEmpty();
  }

  /** Returns the label of a fold of {@code occurrences} by their positions, in English. */
  private static Optional<String> spelled(List<Sibling> occurrences) {
    var noun = ProvisionKind.of(occurrences.getFirst().kind()).noun(occurrences.size());
    return Positions.spelled(occurrences, noun).map(PositionsTest::text);
  }

  private static Optional<String> row(String eId, String kind) {
    return Positions.row(eId, kind).map(PositionsTest::text);
  }

  private static String text(Message message) {
    return Words.in(Locale.UK).text(message);
  }

  private static Sibling sub(String eId) {
    return new Sibling(eId, "subparagraph", "");
  }
}
