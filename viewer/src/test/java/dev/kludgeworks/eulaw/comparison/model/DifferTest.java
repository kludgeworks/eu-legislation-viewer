// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.comparison.model.BuiltTexts.JANUARY;
import static dev.kludgeworks.eulaw.comparison.model.BuiltTexts.MARCH;
import static org.assertj.core.api.Assertions.assertThat;

import dev.kludgeworks.eulaw.comparison.Comparison.Side;
import dev.kludgeworks.eulaw.comparison.ComparisonServices;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.Elements;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Tests {@link Differ} from end to end: a text against itself, and a preamble that only one text
 * has.
 *
 * <p>Each stage has its own tests: {@code PairingTest}, {@code ComparerTest} and {@code
 * ComparedOccurrenceTest}. The edits have {@code EditsTest}, {@code RunsTest} and {@code
 * WordingTest}. The business rules are in viewer/src/test/rules/comparison.
 */
class DifferTest {
  private static final Differ DIFFER = ComparisonServices.get(Differ.class);

  @Test
  void findsNothingBetweenATextAndItself() {
    assertThat(Comparing.differences(DIFFER, MARCH, MARCH).differences()).isEmpty();
  }

  @Test
  void leavesOutAPreambleOnlyOneTextHasAndSaysWhichHasNone() {
    var withPreamble = withPreamble(JANUARY);

    var dropped = Comparing.differences(DIFFER, withPreamble, JANUARY);
    var added = Comparing.differences(DIFFER, JANUARY, withPreamble);
    var both = Comparing.differences(DIFFER, withPreamble, withPreamble);

    assertThat(dropped.differences()).isEmpty();
    assertThat(dropped.withoutPreamble()).isEqualTo(Side.LATER);
    assertThat(added.differences()).isEmpty();
    assertThat(added.withoutPreamble()).isEqualTo(Side.EARLIER);
    assertThat(both.withoutPreamble()).isNull();
  }

  /**
   * {@code text} with a preamble of one recital before its content, as in the consolidation of
   * 2016.
   */
  private static Element withPreamble(Element text) {
    var recital =
        Elements.element(
            "occurrence",
            Map.of("eId", "pbl_1/rct_1", "kind", "recital"),
            List.of(Elements.element("p", Map.of(), List.of(), "Whereas:")),
            "");
    var preamble = Elements.element("preamble", Map.of("eId", "pbl_1"), List.of(recital), "");
    var children = new ArrayList<Element>();
    children.add(preamble);
    children.addAll(text.children());
    return new Element(text.name(), text.attributes(), children, "");
  }
}
