// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.RowFolds;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Shown;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Tests how {@link RowFoldLinks} gives each fold of rows the address of its rows. */
class RowFoldLinksTest {
  private static final String DIFFERENCE = "/eli/reg/2015/35/eng/compare/difference?eId=anx_I";

  @Test
  void givesAFoldTheAddressOfItsTableAndRows() {
    var occurrence = new Element("occurrence", Map.of(), List.of(table(), table()), "");

    assertThat(folds(RowFoldLinks.of(occurrence, DIFFERENCE)))
        .extracting(fold -> fold.attribute(RowFoldLinks.HREF))
        .containsExactly(DIFFERENCE + "&table=0&rows=0-8", DIFFERENCE + "&table=1&rows=0-8");
  }

  @Test
  void givesTheSameAddressesToAnOccurrenceKeptFolded() {
    var occurrence = new Element("occurrence", Map.of(), List.of(table(), table()), "");

    assertThat(RowFoldLinks.of(RowFolds.of(occurrence), DIFFERENCE))
        .isEqualTo(RowFoldLinks.of(occurrence, DIFFERENCE));
  }

  @Test
  void foldsAShownOccurrenceInPlaceWithoutTheListThatItIsAnItemOf() {
    var eId = "anx/pnt_1.2/pnt_a";
    var occurrence = new Element("occurrence", Map.of("eId", eId), List.of(table()), "");
    var list = new Element("list", Map.of(), List.of(), "");
    var shown =
        Shown.alone(
            new Difference(
                eId,
                Kind.CHANGED,
                new Sibling(eId, "point", "(a)"),
                occurrence,
                1,
                0,
                new Difference.Where("anx/pnt_1.2", list, "anx/pnt_1.2", null),
                Difference.Before.nothing(),
                Difference.Tags.none(),
                null,
                List.of()));
    var page =
        CompareAddress.ofFragment(
            "/eli/reg/2015/35/eng/compare/differences",
            LocalDate.of(2026, 3, 22),
            LocalDate.of(2026, 10, 1),
            null,
            null);

    var inPlace = shown.foldedInPlace(page);

    assertThat(shown.folded(page).name()).isEqualTo("list");
    assertThat(inPlace.name()).isEqualTo("occurrence");
    assertThat(inPlace.attribute("eId")).isEqualTo(eId);
    assertThat(folds(inPlace))
        .extracting(fold -> fold.attribute(RowFoldLinks.HREF))
        .containsExactly(shown.fragment(page) + "&table=0&rows=0-8");
  }

  /** Returns a table of rows r0 to r9, the same in both texts, then r10 with a word inserted. */
  private static Element table() {
    var rows = new ArrayList<Element>();
    for (var i = 0; i <= 10; i++) {
      var words = new ArrayList<Element>();
      words.add(new Element("t", Map.of("v", "r" + i), List.of(), ""));
      if (i == 10) {
        words.add(
            new Element(
                "diff:ins",
                Map.of(),
                List.of(new Element("t", Map.of("v", "new"), List.of(), "")),
                ""));
      }
      var cell = new Element("td", Map.of(), List.of(new Element("p", Map.of(), words, "")), "");
      rows.add(new Element("tr", Map.of(), List.of(cell), ""));
    }
    return new Element("table", Map.of(), rows, "");
  }

  private static List<Element> folds(Element element) {
    var folds = new ArrayList<Element>();
    if (element.name().equals(RowFolds.FOLD)) {
      folds.add(element);
    }
    element.children().forEach(child -> folds.addAll(folds(child)));
    return folds;
  }
}
