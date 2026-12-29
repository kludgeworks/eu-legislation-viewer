// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.MARCH;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.OCTOBER;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.articlesRenumbered;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.articlesWithPoint;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.block;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.compared;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.comparer;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.find;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.occurrence;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.BuiltTexts.text;
import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceBuilder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;

/**
 * Tests {@link Comparer}: how it makes each occurrence of the two texts a difference, with its
 * place, its list and its tags. Who made a difference is in the rules (who-made-a-change.feature).
 * These tests cover what no example covers: the tags of the earlier text, and the act of a deleted
 * point in a renumbered article.
 */
class ComparerTest {

  @Test
  void keepsTheListAPointIsAnItemOfWithoutItsItems() {
    var c = difference(compared(MARCH, OCTOBER), "anx/pnt_8.1.2.3/pnt_c", false);
    var list = Objects.requireNonNull(c.where().list());
    assertThat(list.name()).isEqualTo("list");
    assertThat(list.attribute("kind")).isNotBlank();
    assertThat(list.children()).isEmpty();
  }

  @Test
  void namesTheActsThatTagAnOccurrenceInEachText() {
    var c = difference(compared(MARCH, OCTOBER), "anx/pnt_8.1.2.3/pnt_c", false);
    assertThat(c.tags().later())
        .containsExactly(new Tag("32026R0449", Modification.REPLACED, null));
    // In March the point has no tag, and it is in no occurrence that an act put in whole. So it is
    // as the act was published.
    assertThat(c.tags().earlier()).isEmpty();
  }

  @Test
  void resolvesAmendingActFromRenumberedAncestorForDeletedOccurrence() {
    // Another act renumbered the article than replaced it, so the point differs on its own.
    var deleted =
        difference(
            compared(articlesWithPoint(), articlesRenumbered("ActY")), "art_5/par_1/pnt_a", true);
    assertThat(deleted.kind()).isEqualTo(Kind.DELETED);
    assertThat(deleted.where().parent()).isEqualTo("art_6/par_1");
    assertThat(deleted.tags().later())
        .containsExactly(new Tag("ActX", Modification.REPLACED, "art_6"));
  }

  @Test
  void readsTheBlocksOfAProvisionOnceForAllTheParagraphsInsertedInIt() {
    var introduction = block("p", "The operator shall apply these rules.");
    var first = occurrence("art_1/par_1", block("p", "It shall keep a record."));
    var later = new ArrayList<Element>(List.of(introduction, first));
    for (var i = 2; i <= 21; i++) {
      later.add(occurrence("art_1/par_" + i, block("p", "New paragraph " + i + ".")));
    }
    var plain =
        comparer(
            text(occurrence("art_1", introduction, first)),
            text(occurrence("art_1", later.toArray(Element[]::new))));
    var reads = new IdentityHashMap<Element, Integer>();
    var counting =
        new Comparer(
            plain.rules(),
            plain.edits(),
            plain.tags(),
            plain.wording(),
            plain.before(),
            plain.after(),
            plain.pairs(),
            new ReadBlocks(each -> {
              reads.merge(each, 1, Integer::sum);
              return plain.wording().matched(each);
            }));

    assertThat(difference(compared(counting), "art_1/par_21", false).kind())
        .isEqualTo(Kind.INSERTED);
    assertThat(reads).containsEntry(introduction, 1);
    assertThat(reads.values()).containsOnly(1);
  }

  private static DifferenceBuilder difference(
      List<ComparedOccurrence> compared, String eId, boolean earlier) {
    return Objects.requireNonNull(find(compared, eId, earlier).difference(), eId);
  }
}
