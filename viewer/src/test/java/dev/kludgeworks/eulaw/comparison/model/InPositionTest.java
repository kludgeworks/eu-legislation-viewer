// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.kludgeworks.eulaw.comparison.ComparisonServices;
import dev.kludgeworks.eulaw.comparison.Difference;
import dev.kludgeworks.eulaw.comparison.Difference.Kind;
import dev.kludgeworks.eulaw.comparison.Difference.Standing;
import dev.kludgeworks.eulaw.content.AttributeName;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.ElementName;
import dev.kludgeworks.eulaw.content.Mark;
import dev.kludgeworks.eulaw.content.MarkAttribute;
import dev.kludgeworks.eulaw.content.model.LegalTexts;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Tests where {@link InPosition} puts each difference in the later text, on the samples. */
class InPositionTest {
  private static final Differ DIFFER = ComparisonServices.get(Differ.class);
  private static final InPosition IN_POSITION = ComparisonServices.get(InPosition.class);
  private static final String LATER = "02015R1998-20261001";

  @Test
  void placesRealDeletionsBeforeAndAfterTheirAnchors() {
    var later = LegalTexts.stored(LATER);
    var earlier = LegalTexts.stored("02015R1998-20160229");
    var differences = differences(earlier, later);
    var tree = IN_POSITION.of(earlier, later, differences);
    var before = deleted(differences, "anx/pnt_6.3.2.6/pnt_e/idt_1");
    var after = deleted(differences, "anx/pnt_9.1.3.6");

    assertThat(before.where().stands())
        .isEqualTo(new Standing("anx/pnt_6.3.2.6/pnt_e/pnt_i", false));
    assertThat(after.where().stands()).isEqualTo(new Standing("anx/pnt_9.1.3.5", true));
    var all = places(elements(tree).toList());
    var next = liveOccurrence(tree, "anx/pnt_6.3.2.6/pnt_e/pnt_i");
    var previous = liveOccurrence(tree, "anx/pnt_9.1.3.5");
    // The deletions before one anchor follow each other in the order of the differences. The last
    // element of the last of them is directly before the anchor.
    var together =
        differences.stream()
            .filter(d ->
                d.kind() == Kind.DELETED
                    && Objects.equals(before.where().stands(), d.where().stands()))
            .toList();
    assertThat(together.getFirst()).isEqualTo(before);
    var following =
        Stream.concat(
                together.stream().skip(1).map(d -> marked(tree, differences, d)), Stream.of(next))
            .map(all::get)
            .toList();
    var afterEachDeletion =
        together.stream()
            .map(d -> elements(marked(tree, differences, d)).toList().getLast())
            .map(last -> Objects.requireNonNull(all.get(last)) + 1)
            .toList();
    assertThat(following).containsExactlyElementsOf(afterEachDeletion);
    var lastOfPrevious = elements(previous).toList().getLast();
    assertThat(all.get(marked(tree, differences, after)))
        .isEqualTo(Objects.requireNonNull(all.get(lastOfPrevious)) + 1);
  }

  /**
   * Constructed: no sample pair has a deletion that stands inside its own parent. All child
   * occurrences of a real provision are cut, so {@code stands} names the parent itself.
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
                .filter(child ->
                    child.name() != ElementName.LIST && child.name() != ElementName.OCCURRENCE)
                .toList(),
            withChildren.text());
    var from = new Element(later.name(), later.attributes(), List.of(withChildren), "");
    var to = new Element(later.name(), later.attributes(), List.of(withoutChildren), "");
    var differences = Comparing.differences(DIFFER, from, to).differences();
    var deletions = differences.stream().filter(d -> d.kind() == Kind.DELETED).toList();
    assertThat(deletions)
        .isNotEmpty()
        .allSatisfy(d ->
            assertThat(d.where().stands()).isEqualTo(new Standing("anx/pnt_6.3.2.6/pnt_e", true)));

    var tree = IN_POSITION.of(from, to, differences);

    var parent = liveOccurrence(tree, "anx/pnt_6.3.2.6/pnt_e");
    for (var d : deletions) {
      assertThat(elements(parent)).contains(marked(tree, differences, d));
    }
  }

  /**
   * Constructed: no sample pair has a deletion without {@code stands}. The later text has no
   * occurrence that the deletion can stand beside.
   */
  @Test
  void putsADeletionAtTheEndWhenThereAreNoLaterOccurrences() {
    var earlier = LegalTexts.stored("02015R1998-20260101");
    var later = LegalTexts.stored(LATER);
    var point = liveOccurrence(earlier, "anx/pnt_6.8.1.6");
    var preface =
        later.children().stream()
            .filter(child -> child.name() == ElementName.PREFACE)
            .findFirst()
            .orElseThrow();
    var from = new Element(earlier.name(), earlier.attributes(), List.of(preface, point), "");
    var to = new Element(later.name(), later.attributes(), List.of(preface), "");
    var differences = Comparing.differences(DIFFER, from, to).differences();
    assertThat(differences).hasSize(1);
    var difference = differences.getFirst();
    assertThat(difference.where().stands()).isNull();

    var tree = IN_POSITION.of(from, to, differences);

    assertThat(tree.children()).containsExactly(preface, marked(tree, differences, difference));
  }

  // Constructed: a provision loses one of its own paragraphs and keeps its point. The deleted
  // paragraph keeps its place before or after the point, as in the earlier text.
  @Test
  void putsADeletedParagraphBeforeAChildOccurrenceThatStays() {
    var point = BuiltTexts.paragraph("art_1/par_1", "1.", "The point stays.");
    var goes = BuiltTexts.block("p", "The second paragraph goes.");

    assertThat(ownOrder(List.of(stays(), goes, point), point))
        .containsExactly("p", "deleted", "occurrence");
  }

  @Test
  void putsADeletedParagraphAfterAChildOccurrenceThatStays() {
    var point = BuiltTexts.paragraph("art_1/par_1", "1.", "The point stays.");
    var goes = BuiltTexts.block("p", "The last paragraph goes.");

    assertThat(ownOrder(List.of(stays(), point, goes), point))
        .containsExactly("p", "occurrence", "deleted");
  }

  private static Element stays() {
    return BuiltTexts.block("p", "The first paragraph stays.");
  }

  /**
   * Returns the children of the article as the comparison shows them: an earlier article of {@code
   * earlier} with a later article of its first paragraph and {@code point}.
   */
  private static List<String> ownOrder(List<Element> earlier, Element point) {
    var from = BuiltTexts.text(BuiltTexts.occurrence("art_1", earlier.toArray(Element[]::new)));
    var to = BuiltTexts.text(BuiltTexts.occurrence("art_1", stays(), point));
    var differences = Comparing.differences(DIFFER, from, to).differences();
    var article =
        elements(IN_POSITION.of(from, to, differences))
            .filter(element -> "art_1".equals(element.attribute(AttributeName.E_ID)))
            .findFirst()
            .orElseThrow();
    return article.children().stream()
        .map(child ->
            child.name() == ElementName.OCCURRENCE
                ? "occurrence"
                : child.attribute(MarkAttribute.EARLIER) != null ? "deleted" : child.name().value())
        .toList();
  }

  /** Constructed earlier text: the real later text without its annexes. */
  @Test
  void unfoldsAnAnnexInsertedWholeFromTheLaterText() {
    var later = LegalTexts.stored("02018R2019-20250623");
    var earlierChildren =
        later.children().stream().filter(child -> child.name() != ElementName.ANNEXES).toList();
    var earlier = new Element(later.name(), later.attributes(), earlierChildren, later.text());
    var differences = Comparing.differences(DIFFER, earlier, later).differences();
    var kept = differences.stream().map(Difference::kept).toList();
    assertThat(kept).anyMatch(d -> d.annexInserted() && d.whole() != null);

    var tree = IN_POSITION.of(earlier, later, differences);

    assertThat(IN_POSITION.of(earlier, later, kept)).isEqualTo(tree);
    assertThat(laterIds(tree)).containsExactlyElementsOf(laterIds(later));
  }

  @Test
  void keepsAPairedMoveAtItsLaterPosition() {
    var earlier = LegalTexts.stored("02015R1998-20200702");
    var later = LegalTexts.stored("02015R1998-20210315");
    var beforeOccurrences = Comparing.occurrences(earlier);
    var afterOccurrences = Comparing.occurrences(later);
    var prior = endingIn(beforeOccurrences, "pnt_12.4.2.1");
    var moved = endingIn(afterOccurrences, "pnt_12.4.2.1");
    assertThat(prior.parent()).isNotEqualTo(moved.parent());
    var differences = differences(earlier, later);
    assertThat(differences)
        .noneMatch(d -> d.eId().equals(prior.eId()) && d.kind() == Kind.DELETED)
        .noneMatch(d -> d.eId().equals(moved.eId()) && d.kind() == Kind.INSERTED);

    var tree = IN_POSITION.of(earlier, later, differences);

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
      assertThat(marked(tree, differences, each).attribute(AttributeName.E_ID))
          .isEqualTo(each.eId());
      assertThat(marked(tree, differences, each).attribute(MarkAttribute.CHANGE_KIND))
          .isEqualTo("changed");
    }
  }

  /** A page gets the kept differences. They give the tree of the full differences. */
  @ParameterizedTest(name = "{0} -> {1}")
  @MethodSource("consecutiveSamples")
  void keptDifferencesGiveTheTreeOfTheFullDifferences(String from, String to) {
    var earlier = LegalTexts.stored(from);
    var later = LegalTexts.stored(to);
    var differences = differences(earlier, later);
    var kept = differences.stream().map(Difference::kept).toList();

    assertThat(IN_POSITION.of(earlier, later, kept))
        .isEqualTo(IN_POSITION.of(earlier, later, differences));
  }

  /** The pairs of consecutive consolidated sample texts of each act that has more than one. */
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
                .mapToObj(i -> arguments(texts.get(i - 1), texts.get(i))));
  }

  private static List<Difference> differences(Element earlier, Element later) {
    return Comparing.keptDifferences(DIFFER, earlier, later).differences();
  }

  private static Occurrences.Occurrence endingIn(Occurrences occurrences, String end) {
    return occurrences.byEId().values().stream()
        .filter(occurrence -> occurrence.eId().endsWith(end))
        .findFirst()
        .orElseThrow();
  }

  /** Returns the place of each element in {@code elements}, by identity: the first place. */
  private static Map<Element, Integer> places(List<Element> elements) {
    var places = new IdentityHashMap<Element, Integer>();
    IntStream.range(0, elements.size()).forEach(at -> places.putIfAbsent(elements.get(at), at));
    return places;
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
        .filter(element -> number.equals(element.attribute(MarkAttribute.CHANGE)))
        .findFirst()
        .orElseThrow();
  }

  private static Element liveOccurrence(Element tree, String eId) {
    return laterElements(tree)
        .filter(element ->
            element.name() == ElementName.OCCURRENCE
                && eId.equals(element.attribute(AttributeName.E_ID)))
        .findFirst()
        .orElseThrow();
  }

  private static List<String> laterIds(Element element) {
    return laterElements(element)
        .filter(node -> node.name() == ElementName.OCCURRENCE)
        .map(node -> node.attribute(AttributeName.E_ID))
        .filter(Objects::nonNull)
        .toList();
  }

  private static Stream<Element> laterElements(Element element) {
    if (element.attribute(MarkAttribute.EARLIER) != null
        || element.attribute(MarkAttribute.NOTES) != null
        || element.name() == Mark.DEL) {
      return Stream.empty();
    }
    return Stream.concat(
        Stream.of(element), element.children().stream().flatMap(InPositionTest::laterElements));
  }

  private static Stream<Element> elements(Element element) {
    return Stream.concat(
        Stream.of(element), element.children().stream().flatMap(InPositionTest::elements));
  }
}
