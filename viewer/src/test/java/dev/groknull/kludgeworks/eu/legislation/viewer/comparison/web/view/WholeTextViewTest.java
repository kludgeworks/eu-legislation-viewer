// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Before;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Standing;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tags;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Where;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Shown;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests where {@link WholeTextView} puts each difference in the Whole text. The later text and the
 * differences are constructed: Article 1 with its paragraphs 1 and 2 (paragraph 2 holds point (a)
 * in a list), and Article 2.
 */
class WholeTextViewTest {
  static final Element LATER =
      element(
          "body",
          occurrence(
              "art_1",
              element("num"),
              occurrence("art_1/par_1"),
              occurrence("art_1/par_2", element("list", occurrence("art_1/par_2/pnt_a")))),
          occurrence("art_2"));

  static final Shown CHANGED = shown(1, "art_1", Kind.CHANGED, null);
  static final Shown INSERTED = shown(2, "art_2", Kind.INSERTED, null);
  static final Shown BEFORE = shown(3, "art_1a", Kind.DELETED, new Standing("art_2", false));
  static final Shown AFTER =
      shown(4, "art_1/par_3", Kind.DELETED, new Standing("art_1/par_2", true));
  static final Shown NOWHERE = shown(5, "art_3", Kind.DELETED, null);
  static final Shown GONE = shown(6, "art_4", Kind.DELETED, new Standing("art_9", true));

  static final WholeTextView VIEW =
      WholeTextView.of(LATER, List.of(CHANGED, INSERTED, BEFORE, AFTER, NOWHERE, GONE));

  @Test
  void putsAChangedAndAnInsertedDifferenceAtTheirEIds() {
    assertThat(VIEW.at("art_1")).isSameAs(CHANGED);
    assertThat(VIEW.at("art_2")).isSameAs(INSERTED);
    assertThat(VIEW.at("art_1/par_1")).isNull();
    assertThat(VIEW.later()).isSameAs(LATER);
  }

  @Test
  void putsADeletionWhereItStands() {
    assertThat(VIEW.before("art_2")).containsExactly(BEFORE);
    assertThat(VIEW.after("art_2")).isEmpty();
    assertThat(VIEW.after("art_1/par_2")).containsExactly(AFTER);
    assertThat(VIEW.before("art_1/par_2")).isEmpty();
    assertThat(VIEW.at("art_1a")).isNull();
  }

  @Test
  void putsADeletionWithNoPlaceOrBesideAnOccurrenceTheLaterTextHasNotAtTheEnd() {
    assertThat(VIEW.last()).containsExactly(NOWHERE, GONE);
    assertThat(VIEW.after("art_9")).isEmpty();
  }

  @Test
  void hooksEachOccurrenceThatADifferenceIsAtOrStandsBeside() {
    assertThat(VIEW.hooked()).containsExactlyInAnyOrder("art_1", "art_2", "art_1/par_2");
  }

  @Test
  void givesTheOutermostOccurrencesInsideAnOccurrenceInTheOrderOfTheText() {
    assertThat(WholeTextView.inside(LATER.children().getFirst()))
        .extracting(each -> each.attribute("eId"))
        .containsExactly("art_1/par_1", "art_1/par_2");
    assertThat(WholeTextView.inside(occurrence("art_1/par_2/pnt_a"))).isEmpty();
  }

  private static Shown shown(int number, String eId, Kind kind, @Nullable Standing stands) {
    var difference =
        new Difference(
            eId,
            kind,
            new Sibling(eId, "article", eId),
            occurrence(eId),
            0,
            0,
            new Where(null, null, null, stands),
            Before.nothing(),
            Tags.none(),
            null,
            List.of());
    return new Shown(number, difference, Message.of("modification.first"));
  }

  private static Element occurrence(String eId, Element... children) {
    return new Element("occurrence", Map.of("eId", eId), List.of(children), "");
  }

  private static Element element(String name, Element... children) {
    return new Element(name, Map.of(), List.of(children), "");
  }
}
