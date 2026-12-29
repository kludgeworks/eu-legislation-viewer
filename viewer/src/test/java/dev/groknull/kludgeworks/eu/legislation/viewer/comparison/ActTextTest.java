// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.InPosition;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Tests the text of the page of an act on the texts of 2015/1998 of 1 January 2026 and 1 October
 * 2026 (real). Which changes count is given by hand (constructed).
 */
class ActTextTest {
  private static final Element EARLIER = LegalTexts.stored("02015R1998-20260101");
  private static final Element LATER = LegalTexts.stored("02015R1998-20261001");
  private static final ActText.Placing PLACING = ComparisonServices.get(InPosition.class)::of;

  private record Change(Difference difference, boolean counts) implements ActText.Counted {}

  @Test
  void givesEachSignItsChangeInTheOrderOfTheTextAndStepsTheChangesThatCount() {
    var changes = changes();

    var text = ActText.of(EARLIER, LATER, changes, PLACING);

    assertThat(text.signs()).hasSameSizeAs(changes);
    assertThat(text.signs())
        .extracting(ActText.Sign::number)
        .containsExactlyElementsOf(numbersInTheTree(text.element()));
    assertThat(text.signs())
        .allSatisfy(sign -> assertThat(sign.change()).isSameAs(changes.get(sign.number() - 1)));
    var counted = (int) changes.stream().filter(Change::counts).count();
    assertThat(text.signs().stream().filter(ActText.Sign::counts).map(ActText.Sign::step))
        .containsExactlyElementsOf(IntStream.rangeClosed(1, counted).boxed().toList());
    assertThat(text.signs())
        .filteredOn(sign -> !sign.counts())
        .isNotEmpty()
        .allMatch(sign -> sign.step() == null);
    assertThat(text.first())
        .hasValue(text.signs().stream().filter(ActText.Sign::counts).findFirst().orElseThrow());
    assertThat(text.first().orElseThrow().step()).isEqualTo(1);
    assertThat(text.sign(text.signs().getLast().number())).hasValue(text.signs().getLast());
    assertThat(text.sign(0)).isEmpty();
  }

  @Test
  void givesThePlainLaterTextWithNoEarlierTextOrNoChanges() {
    var plain = new ActText<Change>(LATER, List.of());

    assertThat(ActText.of(null, LATER, changes(), PLACING)).isEqualTo(plain);
    assertThat(ActText.of(EARLIER, LATER, List.<Change>of(), PLACING)).isEqualTo(plain);
    assertThat(plain.first()).isEmpty();
  }

  /** Every third change is of a different act. */
  private static List<Change> changes() {
    var differences =
        ComparisonServices.get(Differ.class)
            .differences(
                EARLIER, LegalTexts.tagging(EARLIER), LATER, LegalTexts.tagging(LATER), Set.of())
            .differences();
    var changes = new ArrayList<Change>();
    for (var at = 0; at < differences.size(); at++) {
      changes.add(new Change(differences.get(at), at % 3 != 2));
    }
    return changes;
  }

  private static List<Integer> numbersInTheTree(Element element) {
    return elements(element)
        .map(each -> each.attribute("change"))
        .filter(Objects::nonNull)
        .map(Integer::parseInt)
        .toList();
  }

  private static Stream<Element> elements(Element element) {
    return Stream.concat(
        Stream.of(element), element.children().stream().flatMap(ActTextTest::elements));
  }
}
