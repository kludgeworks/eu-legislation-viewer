// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ChangesInPosition;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Standing;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.RowFolds;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Occurrences;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class ChangesInPositionTest {
  private static final String LATER = "02015R1998-20261001";

  @ParameterizedTest
  @ValueSource(strings = {"02015R1998-20260101", "02015R1998-20160229"})
  void rendersEachDifferenceInPlace(String from) {
    var later = LegalTexts.stored(LATER);
    var differences = Differ.differences(LegalTexts.stored(from), later).differences();
    long start = System.nanoTime();
    var tree = ChangesInPosition.of(later, differences);
    long built = System.nanoTime();
    var signs = new ArrayList<Integer>();
    var html = LegalTextFixtures.changesInPosition(tree, signs);
    long validated = System.nanoTime();
    var serverSigns = new ArrayList<Integer>();
    var serverHtml = LegalTextFixtures.changesInPositionServer(tree, serverSigns);
    long serverRendered = System.nanoTime();
    System.out.printf(
        Locale.ROOT,
        "%s -> %s: %d changes, build %.1f ms, HTML (strict) %.1f ms, HTML (server) %.1f ms,"
            + " %d bytes%n",
        from,
        LATER,
        differences.size(),
        millis(built - start),
        millis(validated - built),
        millis(serverRendered - validated),
        serverHtml.getBytes(StandardCharsets.UTF_8).length);

    assertThat(serverHtml).isEqualTo(html);
    var kept = differences.stream().map(Difference::kept).toList();
    assertThat(ChangesInPosition.of(later, kept)).isEqualTo(tree);

    var numbers = IntStream.rangeClosed(1, differences.size()).boxed().toList();
    var markers = elements(tree).filter(element -> element.attribute("change") != null).toList();
    assertThat(markers)
        .extracting(element -> Integer.parseInt(element.attribute("change")))
        .containsExactlyElementsOf(numbers);
    assertThat(markers)
        .extracting(element -> element.attribute("eId"))
        .containsExactlyElementsOf(differences.stream().map(Difference::eId).toList());
    var parsed = Jsoup.parseBodyFragment(html);
    assertThat(parsed.select("[id^=change-]").eachAttr("id"))
        .containsExactlyElementsOf(numbers.stream().map(number -> "change-" + number).toList());
    assertThat(parsed.select("[id]").eachAttr("id")).doesNotHaveDuplicates();
    assertThat(signs).containsExactlyElementsOf(numbers);
    assertThat(serverSigns).containsExactlyElementsOf(numbers);
    assertThat(laterIds(tree)).containsExactlyElementsOf(laterIds(later));

    if (from.equals("02015R1998-20160229")) {
      var id = "anx/pnt_6.1.3";
      var keptDeletion =
          elements(tree)
              .filter(element -> element.name().equals("deleted"))
              .flatMap(ChangesInPositionTest::elements)
              .filter(element -> id.equals(element.attribute("eId")))
              .toList();
      assertThat(keptDeletion).hasSize(1).allMatch(element -> element.attribute("change") == null);
      assertThat(parsed.getElementsByAttributeValue("id", id)).hasSize(1);
      assertThat(markers)
          .filteredOn(element -> id.equals(element.attribute("eId")))
          .extracting(element -> element.attribute("changeKind"))
          .containsExactly("deleted", "inserted");
    }
    assertThat(parsed.select(".footnote-ref[href^=#]"))
        .allSatisfy(
            ref -> assertThat(parsed.getElementById(ref.attr("href").substring(1))).isNotNull());
  }

  @Test
  void placesRealDeletionsBeforeAndAfterTheirAnchors() {
    var later = LegalTexts.stored(LATER);
    var differences =
        Differ.differences(LegalTexts.stored("02015R1998-20160229"), later).differences();
    var tree = ChangesInPosition.of(later, differences);
    var before = deleted(differences, "anx/pnt_6.3.2.6/pnt_e/idt_1");
    var after = deleted(differences, "anx/pnt_9.1.3.6");

    assertThat(before.where().stands())
        .isEqualTo(new Standing("anx/pnt_6.3.2.6/pnt_e/pnt_i", false));
    assertThat(after.where().stands()).isEqualTo(new Standing("anx/pnt_9.1.3.5", true));
    var all = elements(tree).toList();
    var next = liveOccurrence(tree, "anx/pnt_6.3.2.6/pnt_e/pnt_i");
    var previous = liveOccurrence(tree, "anx/pnt_9.1.3.5");
    // The deletions that stand before one anchor follow each other in the order of the
    // differences. The last element of the last of them is directly before the anchor.
    var together =
        differences.stream()
            .filter(d ->
                d.kind() == Kind.DELETED
                    && Objects.equals(before.where().stands(), d.where().stands()))
            .toList();
    assertThat(together.getFirst()).isEqualTo(before);
    for (int i = 0; i < together.size(); i++) {
      var lastOfDeletion = elements(marked(tree, differences, together.get(i))).toList().getLast();
      var following =
          i + 1 < together.size() ? marked(tree, differences, together.get(i + 1)) : next;
      assertThat(indexOf(all, lastOfDeletion) + 1).isEqualTo(indexOf(all, following));
    }
    var lastOfPrevious = elements(previous).toList().getLast();
    assertThat(indexOf(all, marked(tree, differences, after)))
        .isEqualTo(indexOf(all, lastOfPrevious) + 1);
  }

  /**
   * A constructed case: no sample pair has a deletion that stands inside its own parent. The tree
   * is cut by hand from the real provision "anx/pnt_6.3.2.6/pnt_e" of 2015/1998: all of its child
   * occurrences are removed, so {@code stands} cites the parent itself.
   */
  @Test
  void placesADeletionInsideAParentThatLostAllItsChildOccurrences() {
    var later = LegalTexts.stored(LATER);
    var withChildren =
        liveOccurrence(LegalTexts.stored("02015R1998-20160229"), "anx/pnt_6.3.2.6/pnt_e");
    var withoutChildren =
        new Element(
            withChildren.name(),
            withChildren.attributes(),
            withChildren.children().stream()
                .filter(child -> !child.name().equals("list") && !child.name().equals("occurrence"))
                .toList(),
            withChildren.text());
    var emptiedDiffs =
        Differ.differences(
                new Element(later.name(), later.attributes(), List.of(withChildren), ""),
                new Element(later.name(), later.attributes(), List.of(withoutChildren), ""))
            .differences();
    var emptiedDeletions = emptiedDiffs.stream().filter(d -> d.kind() == Kind.DELETED).toList();
    assertThat(emptiedDeletions)
        .isNotEmpty()
        .allSatisfy(d ->
            assertThat(d.where().stands()).isEqualTo(new Standing("anx/pnt_6.3.2.6/pnt_e", true)));
    var emptiedTree =
        ChangesInPosition.of(
            new Element(later.name(), later.attributes(), List.of(withoutChildren), ""),
            emptiedDiffs);
    var placedParent = liveOccurrence(emptiedTree, "anx/pnt_6.3.2.6/pnt_e");
    for (var d : emptiedDeletions) {
      assertThat(elements(placedParent)).contains(marked(emptiedTree, emptiedDiffs, d));
    }
  }

  /**
   * A constructed case: no sample pair has a deletion without {@code stands}. The two texts are cut
   * by hand from 2015/1998, so that the later text has no occurrence that the deletion can stand
   * beside.
   */
  @Test
  void putsADeletionAtTheEndWhenThereAreNoLaterOccurrences() {
    var earlier = LegalTexts.stored("02015R1998-20260101");
    var later = LegalTexts.stored(LATER);
    var point = liveOccurrence(earlier, "anx/pnt_6.8.1.6");
    var preface =
        later.children().stream()
            .filter(child -> child.name().equals("preface"))
            .findFirst()
            .orElseThrow();
    var from = new Element(earlier.name(), earlier.attributes(), List.of(preface, point), "");
    var to = new Element(later.name(), later.attributes(), List.of(preface), "");
    var differences = Differ.differences(from, to).differences();
    assertThat(differences).hasSize(1);
    var difference = differences.getFirst();
    assertThat(difference.where().stands()).isNull();
    var tree = ChangesInPosition.of(to, differences);
    assertThat(tree.children()).containsExactly(preface, marked(tree, differences, difference));
  }

  @Test
  void keepsTableRowAndCellEditsInTheOccurrenceThatOwnsTheTable() {
    var earlier = LegalTexts.stored("02008R0692-20130701");
    var later = LegalTexts.stored("02008R0692-20150204");
    var differences = Differ.differences(earlier, later).differences();
    var kept = differences.stream().map(Difference::kept).toList();
    assertThat(kept)
        .anyMatch(d -> elements(d.shown()).anyMatch(e -> e.name().equals(RowFolds.FOLD)));

    var tree = ChangesInPosition.of(later, differences);
    assertThat(ChangesInPosition.of(later, kept)).isEqualTo(tree);

    var signs = new ArrayList<Integer>();
    var html =
        Jsoup.parseBodyFragment(LegalTextFixtures.changesInPosition(tree, signs, null, null));
    var plainIds =
        Jsoup.parseBodyFragment(LegalTextFixtures.legalText(later)).select("[id]").eachAttr("id");
    var htmlIds = html.select("[id]").eachAttr("id");
    assertThat(
            htmlIds.stream()
                .filter(id -> !id.startsWith("change-") && !id.startsWith("note-change-"))
                .toList())
        .containsExactlyElementsOf(plainIds);
    assertThat(
            htmlIds.stream()
                .filter(id -> id.startsWith("change-") || id.startsWith("note-change-"))
                .toList())
        .doesNotHaveDuplicates()
        .doesNotContainAnyElementsOf(plainIds);
    var appendix6 = documentOccurrence(html, "anx/anx_I/app_6/pnt_1");
    assertThat(appendix6.select("tr[data-cell=t0-r26] td ins.diff")).isNotEmpty();
    var annex12 = documentOccurrence(html, "anx/anx_XII/pnt_3/pnt_3.3");
    assertThat(annex12.select("tr[data-cell^=del-t] del.diff")).isNotEmpty();
    var point241 = documentOccurrence(html, "anx/anx_I/pnt_2.4.1");
    assertThat(point241.select("[data-cell=t0-r2-c1] ins.diff, [data-cell=t0-r2-c1] del.diff"))
        .isNotEmpty();
    assertThat(signs)
        .containsExactlyElementsOf(IntStream.rangeClosed(1, differences.size()).boxed().toList());
    assertThat(laterIds(tree)).containsExactlyElementsOf(laterIds(later));
  }

  @Test
  void unfoldsAnAnnexInsertedWholeFromTheLaterText() {
    var later = LegalTexts.stored("02018R2019-20250623");
    var earlierChildren =
        later.children().stream().filter(child -> !child.name().equals("annexes")).toList();
    var earlier = new Element(later.name(), later.attributes(), earlierChildren, later.text());
    var differences = Differ.differences(earlier, later).differences();
    var kept = differences.stream().map(Difference::kept).toList();
    assertThat(kept).anyMatch(d -> d.annexInserted() && d.whole() != null);

    var tree = ChangesInPosition.of(later, differences);
    assertThat(ChangesInPosition.of(later, kept)).isEqualTo(tree);
    assertThat(laterIds(tree)).containsExactlyElementsOf(laterIds(later));
  }

  @Test
  void keepsAPairedMoveAtItsLaterPosition() {
    var earlier = LegalTexts.stored("02015R1998-20200702");
    var later = LegalTexts.stored("02015R1998-20210315");
    var beforeOccurrences = Occurrences.of(earlier);
    var afterOccurrences = Occurrences.of(later);

    var prior =
        beforeOccurrences.byEId().values().stream()
            .filter(occurrence -> occurrence.eId().endsWith("pnt_12.4.2.1"))
            .findFirst()
            .orElseThrow();
    var moved =
        afterOccurrences.byEId().values().stream()
            .filter(occurrence -> occurrence.eId().endsWith("pnt_12.4.2.1"))
            .findFirst()
            .orElseThrow();
    assertThat(prior.parent()).isNotEqualTo(moved.parent());

    var differences = Differ.differences(earlier, later).differences();
    assertThat(differences)
        .noneMatch(difference ->
            difference.eId().equals(prior.eId()) && difference.kind() == Kind.DELETED);
    assertThat(differences)
        .noneMatch(difference ->
            difference.eId().equals(moved.eId()) && difference.kind() == Kind.INSERTED);
    var tree = ChangesInPosition.of(later, differences);
    assertThat(elements(liveOccurrence(tree, Objects.requireNonNull(moved.parent()))))
        .contains(liveOccurrence(tree, moved.eId()));

    var movedAndChanged =
        differences.stream()
            .filter(d ->
                d.kind() == Kind.CHANGED
                    && (!beforeOccurrences.byEId().containsKey(d.eId())
                        || !Objects.equals(
                            beforeOccurrences.byEId().get(d.eId()).parent(),
                            Objects.requireNonNull(afterOccurrences.get(d.eId())).parent())))
            .toList();
    assertThat(movedAndChanged).isNotEmpty();
    for (var each : movedAndChanged) {
      assertThat(marked(tree, differences, each).attribute("eId")).isEqualTo(each.eId());
      assertThat(marked(tree, differences, each).attribute("changeKind")).isEqualTo("changed");
    }
  }

  @Test
  void bindsEarlierImagesAndOmitsDuplicateIdsInDeletedContent() {
    var earlierImage =
        new Element("img", Map.of("src", "old.tif", "content", "other"), List.of(), "");
    var laterImage =
        new Element("img", Map.of("src", "new.tif", "content", "other"), List.of(), "");
    var earlierQuote =
        new Element(
            "quotedStructure",
            Map.of("eId", "art_1/qst_1"),
            List.of(new Element("p", Map.of(), List.of(earlierImage), "")),
            "");
    var laterQuote =
        new Element(
            "quotedStructure",
            Map.of("eId", "art_1/qst_1"),
            List.of(new Element("p", Map.of(), List.of(laterImage), "")),
            "");
    var earlierArticle =
        new Element(
            "occurrence", Map.of("eId", "art_1", "kind", "article"), List.of(earlierQuote), "");
    var deletedSibling =
        new Element(
            "occurrence",
            Map.of("eId", "art_1a", "kind", "article"),
            List.of(new Element("p", Map.of(), List.of(earlierImage), "")),
            "");
    var laterArticle =
        new Element(
            "occurrence", Map.of("eId", "art_1", "kind", "article"), List.of(laterQuote), "");
    var from =
        new Element(
            "legalText",
            Map.of("kind", "consolidated"),
            List.of(new Element("body", Map.of(), List.of(earlierArticle, deletedSibling), "")),
            "");
    var to =
        new Element(
            "legalText",
            Map.of("kind", "consolidated"),
            List.of(new Element("body", Map.of(), List.of(laterArticle), "")),
            "");

    var differences = Differ.differences(from, to).differences();
    var tree = ChangesInPosition.of(to, differences);
    var signs = new ArrayList<Integer>();
    var html =
        Jsoup.parseBodyFragment(
            LegalTextFixtures.changesInPosition(
                tree,
                signs,
                new ImageBinding(new TextId(10), Set.of("old.tif"), "v1"),
                new ImageBinding(new TextId(20), Set.of("new.tif"), "v1")));

    assertThat(html.select("[id]").eachAttr("id")).doesNotHaveDuplicates();
    assertThat(html.select(".change-deleted img").eachAttr("src"))
        .containsExactly("/images/10/old.tif?v=v1");
    assertThat(html.select("#art_1 ins.diff img").eachAttr("src"))
        .containsExactly("/images/20/new.tif?v=v1");
  }

  /**
   * The tree from differences cut down by {@link Difference#kept} is the tree from the full
   * differences, for each pair of consecutive sample texts of an act.
   */
  @ParameterizedTest(name = "{0} -> {1}")
  @MethodSource("consecutiveSamples")
  void keptDifferencesGiveTheTreeOfTheFullDifferences(String from, String to) {
    var later = LegalTexts.stored(to);
    var differences = Differ.differences(LegalTexts.stored(from), later).differences();
    var kept = differences.stream().map(Difference::kept).toList();

    assertThat(ChangesInPosition.of(later, kept))
        .isEqualTo(ChangesInPosition.of(later, differences));
  }

  /** The pairs of consecutive sample texts of each act that has more than one. */
  static Stream<Arguments> consecutiveSamples() {
    var byAct = new TreeMap<String, List<String>>();
    LegalTexts.samples()
        .map(path -> path.substring(path.lastIndexOf('/') + 1, path.length() - ".xml".length()))
        .filter(name -> name.startsWith("0") && name.contains("-"))
        .sorted()
        .forEach(name ->
            byAct
                .computeIfAbsent(name.substring(0, name.indexOf('-')), _ -> new ArrayList<>())
                .add(name));
    return byAct.values().stream()
        .flatMap(texts ->
            IntStream.range(1, texts.size())
                .mapToObj(i -> Arguments.of(texts.get(i - 1), texts.get(i))));
  }

  /**
   * Point 2.4.1 of Annex I of 692/2008 has a table with folded rows. The rows that a fold put back
   * refer to footnotes that the change inserted, and the references are marked inserted.
   */
  @Test
  void marksReferencesToInsertedFootnotesInTheRowsOfAFold() {
    var later = LegalTexts.stored("02008R0692-20160101");
    var differences =
        Differ.differences(LegalTexts.stored("02008R0692-20150204"), later).differences();
    var kept = differences.stream().map(Difference::kept).toList();
    assertThat(kept.get(6).eId()).isEqualTo("anx/anx_I/pnt_2.4.1");
    assertThat(elements(kept.get(6).shown())).anyMatch(e -> e.name().equals(RowFolds.FOLD));

    var point = liveOccurrence(ChangesInPosition.of(later, kept), "anx/anx_I/pnt_2.4.1");
    var references =
        elements(point)
            .filter(element -> element.name().equals("footnoteRef"))
            .filter(element ->
                Set.of("#note_10", "#note_11", "#note_13").contains(element.attribute("href")))
            .toList();
    assertThat(references)
        .extracting(element -> element.attribute("href"))
        .contains("#note_10", "#note_11", "#note_13");
    assertThat(references).allMatch(element -> "ins".equals(element.attribute("diff")));
  }

  /**
   * A footnote that the later text has shows one time, where the later text has it, with the mark
   * of the change. The reference in the changed provision goes to it.
   */
  @ParameterizedTest(name = "{0} -> {1}: {2}")
  @CsvSource({
    "02008R0767-20100405, 02008R0767-20260612, art_1/unp_2, note_1, footnote-ins, 1",
    // The later text itself has the same words in two footnotes: note_26 and note_27.
    "02015R1998-20260101, 02015R1998-20261001, anx/level_ATTACHMENT-9-B, note_27, footnote-ins, 2"
  })
  void showsAFootnoteOfTheLaterTextOneTimeWhereTheLaterTextHasIt(
      String from, String to, String provision, String note, String mark, int times) {
    var later = LegalTexts.stored(to);
    var differences = Differ.differences(LegalTexts.stored(from), later).differences();
    var tree = ChangesInPosition.of(later, differences);
    var html =
        Jsoup.parseBodyFragment(LegalTextFixtures.changesInPosition(tree, new ArrayList<>()));

    var shown = documentOccurrence(html, note);
    assertThat(shown.hasClass("footnote")).isTrue();
    assertThat(shown.hasClass(mark)).isTrue();
    var words = shown.select("> :not(.footnote-marker)").text();
    assertThat(words).isNotBlank();
    var plain = Jsoup.parseBodyFragment(LegalTextFixtures.legalText(later));
    assertThat(List.of(html, plain))
        .allSatisfy(document ->
            assertThat(document.select(".footnote"))
                .filteredOn(
                    footnote -> footnote.select("> :not(.footnote-marker)").text().equals(words))
                .hasSize(times));
    assertThat(html.select("[id^=note-change-]"))
        .noneMatch(footnote -> footnote.text().contains(words));
    var references =
        documentOccurrence(html, provision).select(".footnote-ref[href=#" + note + "]");
    assertThat(references).isNotEmpty();
    assertThat(html.select(".footnote-ref[href^=#]"))
        .allSatisfy(
            ref -> assertThat(html.getElementById(ref.attr("href").substring(1))).isNotNull());
  }

  /**
   * In 2015/1998, the change of point (e) of point 6.3.2.6 from 29 February 2016 to 7 June 2017
   * shows the indents that it deleted. They show removed, as a deleted change does.
   */
  @Test
  void showsAProvisionDeletedInsideAChangedOneRemoved() {
    var later = LegalTexts.stored("02015R1998-20170607");
    var differences =
        Differ.differences(LegalTexts.stored("02015R1998-20160229"), later).differences();
    var html =
        Jsoup.parseBodyFragment(
            LegalTextFixtures.changesInPosition(
                ChangesInPosition.of(later, differences), new ArrayList<>()));

    var point = documentOccurrence(html, "anx/pnt_6.3.2.6/pnt_e");
    assertThat(point.hasClass("change-changed")).isTrue();
    var removed = point.select(".occurrence.removed");
    assertThat(removed).isNotEmpty();
    assertThat(removed).allMatch(occurrence -> occurrence.select("del.diff").hasText());
  }

  private static int indexOf(List<Element> all, Element element) {
    for (int i = 0; i < all.size(); i++) {
      if (all.get(i) == element) {
        return i;
      }
    }
    return -1;
  }

  private static org.jsoup.nodes.Element documentOccurrence(Document document, String eId) {
    return Objects.requireNonNull(document.getElementById(eId));
  }

  private static Difference deleted(List<Difference> differences, String eId) {
    return differences.stream()
        .filter(change -> change.kind() == Kind.DELETED && change.eId().equals(eId))
        .findFirst()
        .orElseThrow();
  }

  private static Element marked(Element tree, List<Difference> differences, Difference difference) {
    var number = Integer.toString(differences.indexOf(difference) + 1);
    return elements(tree)
        .filter(element -> number.equals(element.attribute("change")))
        .findFirst()
        .orElseThrow();
  }

  private static Element liveOccurrence(Element tree, String eId) {
    return laterElements(tree)
        .filter(
            element -> element.name().equals("occurrence") && eId.equals(element.attribute("eId")))
        .findFirst()
        .orElseThrow();
  }

  private static double millis(long nanos) {
    return (double) nanos / TimeUnit.MILLISECONDS.toNanos(1);
  }

  private static List<String> laterIds(Element element) {
    return laterElements(element)
        .filter(node -> node.name().equals("occurrence"))
        .map(node -> node.attribute("eId"))
        .filter(Objects::nonNull)
        .toList();
  }

  private static Stream<Element> laterElements(Element element) {
    if (element.attribute("diff:earlier") != null
        || element.attribute("diff:notes") != null
        || element.name().equals("diff:del")) {
      return Stream.empty();
    }
    return Stream.concat(
        Stream.of(element),
        element.children().stream().flatMap(ChangesInPositionTest::laterElements));
  }

  private static Stream<Element> elements(Element element) {
    return Stream.concat(
        Stream.of(element), element.children().stream().flatMap(ChangesInPositionTest::elements));
  }
}
