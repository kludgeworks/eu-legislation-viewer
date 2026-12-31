// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.comparison.model.BuiltTexts.MARCH;
import static dev.kludgeworks.eulaw.comparison.model.BuiltTexts.OCTOBER;
import static dev.kludgeworks.eulaw.comparison.model.BuiltTexts.descendants;
import static org.assertj.core.api.Assertions.assertThat;

import dev.kludgeworks.eulaw.comparison.ComparisonServices;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.ElementName;
import dev.kludgeworks.eulaw.content.Mark;
import java.util.Objects;
import org.junit.jupiter.api.Test;

/**
 * Tests {@link Runs}: how the edits of a block are written. Each run of inserted or deleted words
 * is in {@code diff:ins} or {@code diff:del}, around text only, so that each element keeps its
 * parent. The block is point 8.1.2.3(c) of 2015/1998, of 22 March and 1 October 2026.
 */
class RunsTest {

  @Test
  void keepsTheTextsStructureAroundItsEdits() {
    var edited = ComparisonServices.get(Edits.class).compared(p(MARCH), p(OCTOBER)).element();

    assertThat(edited.name()).isEqualTo(ElementName.P);
    assertThat(edited.children()).extracting(Element::name).contains(ElementName.T, Mark.INS);
    assertThat(descendants(edited))
        .filteredOn(element -> element.name() instanceof Mark)
        .isNotEmpty()
        .allSatisfy(edit ->
            assertThat(edit.children()).extracting(Element::name).containsOnly(ElementName.T));
  }

  private static Element p(Element text) {
    return Objects.requireNonNull(Comparing.occurrences(text).get("anx/pnt_8.1.2.3/pnt_c"))
        .blocks()
        .stream()
        .filter(block -> block.name() == ElementName.P)
        .findFirst()
        .orElseThrow();
  }
}
