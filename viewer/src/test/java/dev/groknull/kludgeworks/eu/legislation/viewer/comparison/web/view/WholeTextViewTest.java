// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Before;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Standing;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tags;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Where;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ComparisonViews;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Shown;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBindings;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jsoup.Jsoup;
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
    return new Shown(number, difference);
  }

  private static Map<Integer, SidenoteView> sidenotes(int count) {
    var note =
        new SidenoteView(
            Message.of("sidenote.act").with("act", "2026/449"),
            Attribution.NONE,
            List.of(),
            null,
            null);
    var sidenotes = new HashMap<Integer, SidenoteView>();
    for (var number = 1; number <= count; number++) {
      sidenotes.put(number, note);
    }
    return sidenotes;
  }

  private static Element occurrence(String eId, Element... children) {
    return new Element("occurrence", Map.of("eId", eId), List.of(children), "");
  }

  private static Element element(String name, Element... children) {
    return new Element(name, Map.of(), List.of(children), "");
  }

  @Test
  void showsTheWholeLaterTextWithTheEditsOfItsDifferencesInPlace() {
    var whole = RecordedComparison.marchToOctober().wholeView();

    assertThat(whole.select("nav.views [aria-current]").eachText()).containsExactly("Whole text");
    assertThat(whole.select(".controls b").text()).isEqualTo("6 provisions are different");
    assertThat(whole.select("section.difference").eachAttr("id"))
        .containsExactly(
            "difference-1",
            "difference-2",
            "difference-3",
            "difference-4",
            "difference-5",
            "difference-6");
    assertThat(whole.select("details.fold")).isEmpty();
    var a = Objects.requireNonNull(whole.getElementById("anx/pnt_8.1.2.3/pnt_a"));
    assertThat(a.closest("section.difference")).isNull();
    assertThat(a.tagName()).isEqualTo("div");
    assertThat(a.hasClass("occurrence")).isTrue();
    var c = Objects.requireNonNull(whole.getElementById("anx/pnt_8.1.2.3/pnt_c"));
    assertThat(Objects.requireNonNull(c.parent()).id()).isEqualTo("difference-1");
    assertThat(whole.select("#difference-1 .sidenote .made").text())
        .isEqualTo("Replaced by 2026/449");
    assertThat(whole.select(".outline-follow .where").text()).isEqualTo("6 differences");
  }

  /** 2017/815 changed the heading of the annex: the points of the annex follow its difference. */
  @Test
  void writesTheOccurrencesInAChangedProvisionAfterItsEdits() {
    var comparison =
        RecordedComparison.of(
            RecordedComparison.AVSEC,
            "32015R1998",
            LocalDate.of(2016, 2, 29),
            LocalDate.of(2017, 6, 7));
    assertThat(comparison.shown().getFirst().difference().eId()).isEqualTo("anx");

    var annex = comparison.wholeView().expectFirst("section.difference#difference-1");
    assertThat(annex.attr("data-kind")).isEqualTo("changed");
    assertThat(annex.select("[id^='anx/']")).isEmpty();
    assertThat(Objects.requireNonNull(annex.nextElementSibling()).id()).isEqualTo("anx/pnt_1");
  }

  /**
   * 2024/1619 deleted provisions of 2013/36 that stand before or after an occurrence of the later
   * text. Deletions and differences beside each other stand together.
   */
  @Test
  void writesEachDeletionBeforeOrAfterTheOccurrenceWhereItStands() {
    var crd =
        RecordedComparison.of(
            "/eli/dir/2013/36/eng/compare",
            "32013L0036",
            LocalDate.of(2025, 1, 17),
            LocalDate.of(2026, 1, 11));
    var whole = crd.wholeView();
    var eIds = new HashMap<String, String>();
    crd.shown().forEach(each -> eIds.put("difference-" + each.number(), each.difference().eId()));

    var sides = new HashSet<Boolean>();
    for (var shown : crd.shown()) {
      var stands = shown.difference().where().stands();
      if (shown.difference().kind() != Kind.DELETED || stands == null) {
        continue;
      }
      org.jsoup.nodes.@Nullable Element at = whole.expectFirst("#difference-" + shown.number());
      while (at != null
          && eIds.containsKey(at.id())
          && !Objects.equals(eIds.get(at.id()), stands.eId())) {
        at = stands.after() ? at.previousElementSibling() : at.nextElementSibling();
      }
      var found = Objects.requireNonNull(at, () -> "No occurrence beside " + shown.number());
      // An occurrence holds the occurrences in it, so a deletion after it follows them too.
      assertThat(eIds.getOrDefault(found.id(), found.id()))
          .as("the occurrence where %s stands", shown.difference().eId())
          .matches(eId ->
              eId.equals(stands.eId()) || stands.after() && eId.startsWith(stands.eId() + "/"));
      sides.add(stands.after());
    }
    assertThat(sides).containsExactlyInAnyOrder(true, false);
  }

  @Test
  void writesADeletionWithNoPlaceInTheLaterTextAtTheEnd() {
    var page =
        CompareAddress.ofFragment(
            "/eli/reg_impl/2015/1998/eng/compare/differences",
            LocalDate.of(2026, 3, 22),
            LocalDate.of(2026, 10, 1),
            null,
            null);
    var view =
        new ComparedView(
            new DifferencesView(
                Message.of("differences.count").with("count", 6),
                List.of(),
                List.of(1, 2, 3, 4, 5, 6)),
            new OutlineView(List.of()),
            sidenotes(6),
            SidenotePieces.of(List.of()),
            page,
            ControlsView.views(page, ComparisonView.WHOLE),
            new ControlsView.Legend(false, false, false, null));

    var text =
        Jsoup.parse(
                ComparisonViews.whole(
                    RecordedComparison.WORDS, view, VIEW, new ImageBindings(null, null)))
            .expectFirst("div.whole-text");

    assertThat(text.children().stream().map(org.jsoup.nodes.Element::id).toList())
        .endsWith("difference-5", "difference-6");
  }
}
