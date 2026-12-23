// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.DifferenceViews;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.DifferencesWrittenComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Shown;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBinding;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBindings;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests the wording at one place of a comparison and the wording of one provision on the two days,
 * on constructed differences of 2015/1998 between its consolidations of 22 March and 1 October
 * 2026.
 */
class PlaceWrittenTest {
  private static final Words WORDS = Words.in(Locale.UK);
  private static final CompareAddress PAGE =
      CompareAddress.ofFragment(
          "/eli/reg_impl/2015/1998/eng/compare/place",
          LocalDate.of(2026, 3, 22),
          LocalDate.of(2026, 10, 1),
          null,
          null);
  private static final List<Shown> ALL =
      List.of(shown(Kind.INSERTED), shown(Kind.DELETED), shown(Kind.CHANGED));

  @Test
  void aPlaceWithNoDifferenceSaysSo() {
    var place = place(List.of(), null);

    assertThat(place.body().children()).hasSize(1);
    assertThat(place.expectFirst("p.hint").text()).isEqualTo(WORDS.text("place.same"));
  }

  @Test
  void aLeadSaysItsWordsInAHint() {
    var lead = Message.of("place.tagged").with("act", "2026/449");

    assertThat(place(ALL, lead).expectFirst("p.hint").text()).isEqualTo(WORDS.text(lead));
    assertThat(place(ALL, null).select("p.hint")).isEmpty();
  }

  @Test
  void eachDifferenceOfAPlaceHasTheClassOfItsKind() {
    assertThat(place(ALL, null).select("div.book > div.place-difference").eachAttr("class"))
        .containsExactly(
            "place-difference difference-inserted",
            "place-difference difference-deleted",
            "place-difference difference-changed");
  }

  @Test
  void sidesWithNoDifferenceSaySo() {
    var sides = sides(List.of());

    assertThat(sides.body().children()).hasSize(1);
    assertThat(sides.expectFirst("p.hint").text()).isEqualTo(WORDS.text("sides.same"));
  }

  @Test
  void aSideWithoutTheProvisionSaysSo() {
    var rows = sides(ALL).select("div.ledger-row");

    assertThat(rows.eachAttr("data-kind")).containsExactly("inserted", "deleted", "changed");
    assertThat(rows.stream().map(row -> row.select("> div.from > p.absent").size()))
        .containsExactly(1, 0, 0);
    assertThat(rows.stream().map(row -> row.select("> div.to > p.absent").size()))
        .containsExactly(0, 1, 0);
  }

  @Test
  void theHeadNamesTheTwoDays() {
    var days = sides(ALL).select("div.ledger-head > div.column > span.day");

    assertThat(days.eachText())
        .containsExactly(
            WORDS.text(Message.of("date.plain").with("day", PAGE.earlier())),
            WORDS.text(Message.of("date.plain").with("day", PAGE.later())));
  }

  @Test
  void aDeletedDifferenceHasTheImagesOfTheEarlierText() {
    var images =
        new ImageBindings(
            new ImageBinding(new TextId(20), Set.of("new.tif"), "v1"),
            new ImageBinding(new TextId(10), Set.of("old.tif"), "v1"));
    var shown =
        List.of(
            ComponentFixtures.alone(ComponentFixtures.pictured(Kind.DELETED, "old.tif")),
            ComponentFixtures.alone(ComponentFixtures.pictured(Kind.CHANGED, "old.tif")));

    var place = Jsoup.parse(DifferenceViews.place(WORDS, shown, PAGE, null, images));
    var sides = Jsoup.parse(DifferenceViews.sides(WORDS, shown, PAGE, images));

    assertThat(place.select("div.difference-deleted img.img").eachAttr("src"))
        .containsExactly("/images/10/old.tif?v=v1");
    assertThat(place.select("div.difference-changed img")).isEmpty();
    assertThat(place.select("div.difference-changed span.img[data-src='old.tif']")).hasSize(1);
    assertThat(
            sides.select("div.ledger-row[data-kind='deleted'] > div.from img.img").eachAttr("src"))
        .containsExactly("/images/10/old.tif?v=v1");
    assertThat(sides.select("div.ledger-row[data-kind='changed'] img")).isEmpty();
  }

  private static Shown shown(Kind kind) {
    return ComponentFixtures.alone(ComponentFixtures.difference(kind, kind.name()));
  }

  private static Document place(List<Shown> shown, @Nullable Message lead) {
    return Jsoup.parse(DifferencesWrittenComponents.place(WORDS, shown, PAGE, lead));
  }

  private static Document sides(List<Shown> shown) {
    return Jsoup.parse(DifferencesWrittenComponents.sides(WORDS, shown, PAGE));
  }
}
