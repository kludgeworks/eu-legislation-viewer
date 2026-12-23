// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Before;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Standing;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tags;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Where;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.SynopsisWrittenComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Shown;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jsoup.Jsoup;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests how the Whole text view is written. The later text and the differences are constructed:
 * Article 1 with its paragraphs 1 and 2, and Article 2. Article 1 is changed, Article 1a was
 * deleted before Article 2, paragraph 3 of Article 1 was deleted after paragraph 2, and Article 3
 * was deleted with no place, so it goes at the end.
 */
class WholeWrittenTest {
  private static final Words WORDS = Words.in(Locale.UK);
  private static final CompareAddress PAGE =
      CompareAddress.ofFragment(
          "/eli/reg_impl/2015/1998/eng/compare/whole",
          LocalDate.of(2026, 3, 22),
          LocalDate.of(2026, 10, 1),
          null,
          null);
  private static final Element LATER =
      new Element(
          "body",
          Map.of(),
          List.of(
              occurrence(
                  "art_1",
                  text("Article 1 later"),
                  occurrence("art_1/par_1", text("Paragraph 1")),
                  occurrence("art_1/par_2", text("Paragraph 2"))),
              occurrence("art_2", text("Article 2 as it is"))),
          "");
  private static final org.jsoup.nodes.Element TEXT =
      Jsoup.parse(
              SynopsisWrittenComponents.whole(
                  WORDS,
                  view(),
                  WholeTextView.of(
                      LATER,
                      List.of(
                          shown(1, "art_1", Kind.CHANGED, null, "Article 1 edits"),
                          shown(2, "art_1a", Kind.DELETED, new Standing("art_2", false), "1a"),
                          shown(
                              3,
                              "art_1/par_3",
                              Kind.DELETED,
                              new Standing("art_1/par_2", true),
                              "3"),
                          shown(4, "art_3", Kind.DELETED, null, "Article 3")))))
          .expectFirst("div.whole-text");

  @Test
  void aChangedProvisionShowsItsEditsAndThenTheOccurrencesInIt() {
    var changed = "section.difference[data-kind=changed]";

    assertThat(TEXT.expectFirst(changed).text())
        .contains("Article 1 edits")
        .doesNotContain("Paragraph 1");
    assertThat(TEXT.expectFirst(changed + " + *").text()).isEqualTo("Paragraph 1");
    assertThat(TEXT.expectFirst(changed + " + * + *").text()).isEqualTo("Paragraph 2");
  }

  @Test
  void aDeletionStandsBeforeOrAfterItsOccurrenceOrAtTheEnd() {
    assertThat(TEXT.expectFirst("#difference-2 + *").text()).isEqualTo("Article 2 as it is");
    assertThat(TEXT.select(":has(+ #difference-3)").text()).isEqualTo("Paragraph 2");
    assertThat(TEXT.expectFirst("> :last-child").id()).isEqualTo("difference-4");
  }

  @Test
  void anOccurrenceThatIsNotADifferenceIsWrittenAsItIs() {
    var article2 = TEXT.expectFirst("#difference-2 + *");

    assertThat(article2.tagName()).isEqualTo("div");
    assertThat(article2.hasClass("occurrence")).isTrue();
    assertThat(article2.select("section.difference")).isEmpty();
  }

  private static ComparedView view() {
    return new ComparedView(
        new DifferencesView(
            Message.of("differences.count").with("count", 4), List.of(), List.of(1, 2, 3, 4)),
        new OutlineView(List.of()),
        Map.of(),
        SidenotePieces.of(List.of()),
        PAGE,
        ControlsView.views(PAGE, ComparisonView.WHOLE),
        new ControlsView.Legend(false, false, false, null));
  }

  private static Shown shown(
      int number, String eId, Kind kind, @Nullable Standing stands, String words) {
    var edits = new Element("diff:ins", Map.of(), List.of(text(words)), "");
    var difference =
        new Difference(
            eId,
            kind,
            new Sibling(eId, "article", eId),
            occurrence(eId, edits),
            0,
            0,
            new Where(null, null, null, stands),
            Before.nothing(),
            Tags.none(),
            null,
            List.of());
    return new Shown(number, difference, ComponentFixtures.label(difference));
  }

  private static Element occurrence(String eId, Element... children) {
    return new Element("occurrence", Map.of("eId", eId), List.of(children), "");
  }

  private static Element text(String words) {
    return new Element(
        "p", Map.of(), List.of(new Element("t", Map.of("v", words), List.of(), "")), "");
  }
}
