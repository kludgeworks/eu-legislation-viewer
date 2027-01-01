// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.content.ElementName.DELETED;
import static dev.kludgeworks.eulaw.content.ElementName.FOOTNOTE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.kludgeworks.eulaw.comparison.ComparisonServices;
import dev.kludgeworks.eulaw.comparison.Difference;
import dev.kludgeworks.eulaw.content.AttributeName;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.ElementName;
import dev.kludgeworks.eulaw.content.Mark;
import dev.kludgeworks.eulaw.content.MarkAttribute;
import dev.kludgeworks.eulaw.content.OnlyIn;
import dev.kludgeworks.eulaw.content.model.LegalTexts;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests the footnotes of the later text with each change in its position, on the samples: {@link
 * LaterNotes}, {@link ChangeFootnotes} and the references that {@link Edits#referring} marks.
 */
class FootnotesInPositionTest {
  private static final Differ DIFFER = ComparisonServices.get(Differ.class);
  private static final InPosition IN_POSITION = ComparisonServices.get(InPosition.class);
  private static final Wording WORDING = ComparisonServices.get(Wording.class);
  private static final String COPY = "note-change-";

  /**
   * From 4 February 2015 to 1 January 2016, the table of point 2.4.1 of Annex I got footnote
   * note_14. The footnotes note_9 to note_13 have the same eId and words in the two texts.
   */
  @Test
  void marksOnlyTheNewFootnoteOfAChangedTableAndItsReferences() {
    var earlier = LegalTexts.stored("02008R0692-20150204");
    var later = LegalTexts.stored("02008R0692-20160101");
    var differences = differences(earlier, later).stream().map(Difference::kept).toList();
    assertThat(differences.get(6).eId()).isEqualTo("anx/anx_I/pnt_2.4.1");
    assertThat(elements(differences.get(6).shown()))
        .anyMatch(element -> element.name() == Mark.ROWS);
    var tree = IN_POSITION.of(earlier, later, differences);

    var point = shown(tree, "anx/anx_I/pnt_2.4.1");
    var notes = footnotes(point);
    assertThat(notes)
        .extracting(FootnotesInPositionTest::anchor)
        .containsExactly("note_9", "note_10", "note_11", "note_12", "note_13", "note_14");
    assertThat(notes)
        .filteredOn(FootnotesInPositionTest::inserted)
        .extracting(FootnotesInPositionTest::anchor)
        .containsExactly("note_14");
    assertThat(notes.stream().flatMap(FootnotesInPositionTest::edits).map(WORDING::joined))
        .containsExactly(said(shown(later, "note_14")));
    assertThat(copies(tree)).isEmpty();
    for (var note : notes) {
      assertThat(footnotes(tree, said(note))).hasSize(1);
    }
    var references = references(point);
    assertThat(references)
        .extracting(FootnotesInPositionTest::target)
        .containsOnly(
            "#note_8", "#note_9", "#note_10", "#note_11", "#note_12", "#note_13", "#note_14");
    var inserted = references.stream().filter(FootnotesInPositionTest::inserted).toList();
    assertThat(inserted)
        .extracting(FootnotesInPositionTest::target)
        .containsExactly("#note_12", "#note_14");
    // The words before each inserted reference are inserted.
    assertThat(beforeInsertedReferences(point)).hasSize(2).containsOnly(Mark.INS.value());
  }

  /**
   * Of 31 July 2008, the provision referred to one footnote "Delete where not applicable …". Of 19
   * June 2011, it refers to two footnotes with these words, note_33 and note_40. Neither reference
   * is inserted.
   */
  @Test
  void keepsNoMarkOnAReferenceToWordsThatTheProvisionReferredToBefore() {
    var earlier = LegalTexts.stored("02008R0692-20080731");
    var later = LegalTexts.stored("02008R0692-20110619");
    var tree = IN_POSITION.of(earlier, later, differences(earlier, later));

    var point =
        shown(
            tree,
            "anx/anx_I/app_4/anx_Addendum-to-EC-type-approval-certificate-No/pnt_2/pnt_2.1/level_1");
    assertThat(point.attribute(MarkAttribute.CHANGE_KIND)).isEqualTo("changed");
    assertThat(said(shown(tree, "note_40")))
        .isEqualTo(said(shown(tree, "note_33")))
        .startsWith("Delete where not applicable");
    var references =
        references(point).stream()
            .filter(reference -> List.of("#note_33", "#note_40").contains(target(reference)))
            .toList();
    assertThat(references)
        .extracting(FootnotesInPositionTest::target)
        .contains("#note_33", "#note_40");
    assertThat(references).noneMatch(FootnotesInPositionTest::inserted);
  }

  /**
   * A footnote that the earlier text has, with the same words, has no mark, also when a provision
   * that an act inserted refers to it. Each shows as many times as in the later text.
   */
  @ParameterizedTest(name = "{0} -> {1}: {2}")
  @CsvSource({
    // The citation pbl_1/cit_2 refers to the same footnote in the two texts.
    "02008R0692-20130701, 02008R0692-20150204, note_1,"
        + " anx/anx_I/app_4/anx_Addendum-to-EC-type-approval-certificate-No/pnt_4.2.11, true",
    // About 60 provisions that did not change refer to this footnote.
    "02008R0692-20120604, 02008R0692-20120802, note_14,"
        + " anx/anx_I/app_3/pnt_3/pnt_3.2/pnt_3.2.2/pnt_3.2.2.1, true",
    // The provision moved with the same words and keeps its footnote reference.
    "02008R0692-20080731, 02008R0692-20110619, note_31,"
        + " anx/anx_I/app_4/level_SECTION-I/pnt_0.3/level_1, false"
  })
  void showsAFootnoteThatTheEarlierTextHasWithoutAMark(
      String from, String to, String note, String eId, boolean inserted) {
    var earlier = LegalTexts.stored(from);
    var later = LegalTexts.stored(to);
    var tree = IN_POSITION.of(earlier, later, differences(earlier, later));

    var footnote = shown(tree, note);
    var words = said(footnote);
    assertThat(footnotes(earlier, words)).isNotEmpty();
    assertThat(inserted(footnote)).isFalse();
    assertThat(edits(footnote)).isEmpty();
    assertThat(footnotes(tree, words)).hasSameSizeAs(footnotes(later, words));
    var provision = shown(tree, eId);
    assertThat("inserted".equals(provision.attribute(MarkAttribute.CHANGE_KIND)))
        .isEqualTo(inserted);
    assertThat(provision.attribute(MarkAttribute.CHANGE_KIND)).isNotEqualTo("changed");
    assertThat(references(provision))
        .filteredOn(reference -> target(reference).equals("#" + note))
        .isNotEmpty()
        .allMatch(reference -> inserted(reference) == inserted);
  }

  /**
   * From 31 December 2021 to 1 January 2026, provisions that refer to the footnote that cites the
   * basic regulation were deleted. The later text has seven footnotes with these words, and so has
   * the text with the changes: the removed references go to a footnote of the later text.
   */
  @Test
  void sendsARemovedReferenceToTheFootnoteOfTheLaterTextWithTheSameWords() {
    var earlier = LegalTexts.stored("02015R1998-20211231");
    var later = LegalTexts.stored("02015R1998-20260101");
    var tree = IN_POSITION.of(earlier, later, differences(earlier, later));
    var words =
        footnotes(later).stream()
            .map(FootnotesInPositionTest::said)
            .filter(said -> said.startsWith("Regulation (EC) No 300/2008 of the"))
            .findFirst()
            .orElseThrow();

    assertThat(footnotes(later, words)).hasSize(7);
    assertThat(footnotes(tree, words)).hasSize(7);
    assertThat(copies(tree)).isEmpty();
    var removed =
        elements(tree)
            .filter(element -> "deleted".equals(element.attribute(MarkAttribute.CHANGE_KIND)))
            .flatMap(deletion -> references(deletion).stream())
            .toList();
    assertThat(removed).isNotEmpty();
    var anchors = anchors(tree);
    assertThat(removed)
        .allSatisfy(reference -> assertThat(anchors).containsKey(target(reference).substring(1)));
    assertThat(removed)
        .anySatisfy(reference ->
            assertThat(said(Objects.requireNonNull(anchors.get(target(reference).substring(1)))))
                .isEqualTo(words));
  }

  /**
   * For each pair of consecutive samples and two long pairs: each footnote of the later text shows
   * as many times as in the later text, and only a removed footnote whose words the later text does
   * not have shows in addition. A footnote is inserted only if the earlier text has no footnote
   * with its words, and a new footnote has a mark. Each reference goes to one footnote.
   */
  @ParameterizedTest(name = "{0} -> {1}")
  @MethodSource("consecutiveAndLongPairs")
  void showsEachFootnoteAsTheLaterTextHasItWithTheMarkOfTheFootnote(String from, String to) {
    var earlier = LegalTexts.stored(from);
    var later = LegalTexts.stored(to);
    var tree = IN_POSITION.of(earlier, later, differences(earlier, later));

    var laterWords = counted(footnotes(later), FootnotesInPositionTest::said);
    var shown = footnotes(tree).stream().filter(note -> !copy(note)).toList();
    assertThat(counted(shown, FootnotesInPositionTest::said))
        .containsExactlyInAnyOrderEntriesOf(laterWords);
    var anchors = anchors(tree);
    var targets = references(tree).stream().map(FootnotesInPositionTest::target).toList();
    assertThat(copies(tree))
        .allSatisfy(copy -> {
          assertThat(laterWords).doesNotContainKey(removedWords(copy));
          assertThat(targets).contains("#" + anchor(copy));
        });

    var earlierWords = new HashSet<String>();
    liveFootnotes(earlier).forEach(note -> earlierWords.add(WORDING.matched(note)));
    for (var note : liveFootnotes(later)) {
      var eId = Objects.requireNonNull(note.attribute(AttributeName.E_ID));
      var placed = Objects.requireNonNull(anchors.get(eId));
      boolean had = earlierWords.contains(WORDING.matched(note));
      assertThat(inserted(placed) && had)
          .as("%s is inserted, but the earlier text has it", eId)
          .isFalse();
      assertThat(had || inserted(placed) || edits(placed).findAny().isPresent())
          .as("%s is new, but has no mark", eId)
          .isTrue();
    }
    var ids = ids(tree);
    assertThat(targets)
        .allSatisfy(target -> {
          assertThat(target).startsWith("#");
          assertThat(ids).filteredOn(target.substring(1)::equals).hasSize(1);
        });
  }

  /** The pairs of consecutive samples, and two pairs of texts that are far apart. */
  static Stream<Arguments> consecutiveAndLongPairs() {
    return Stream.concat(
        InPositionTest.consecutiveSamples(),
        Stream.of(
            arguments("02008R0767-20100405", "02008R0767-20260612"),
            arguments("02015R1998-20160229", "02015R1998-20261001")));
  }

  /**
   * A footnote of the later text shows where the later text has it, with the mark of the change,
   * and the reference in the changed provision goes to it.
   */
  @ParameterizedTest(name = "{0} -> {1}: {3}")
  @CsvSource({
    "02008R0767-20100405, 02008R0767-20260612, art_1/unp_2, note_1, 1",
    // The later text itself has the same words in two footnotes: note_26 and note_27.
    "02015R1998-20260101, 02015R1998-20261001, anx/level_ATTACHMENT-9-B, note_27, 2"
  })
  void showsAFootnoteOfTheLaterTextOneTimeWhereTheLaterTextHasIt(
      String from, String to, String provision, String note, int times) {
    var earlier = LegalTexts.stored(from);
    var later = LegalTexts.stored(to);
    var tree = IN_POSITION.of(earlier, later, differences(earlier, later));

    var footnote = shown(tree, note);
    assertThat(footnote.name()).isEqualTo(FOOTNOTE);
    assertThat(inserted(footnote)).isTrue();
    var words = said(footnote);
    assertThat(words).isNotBlank();
    assertThat(footnotes(tree, words)).hasSize(times);
    assertThat(footnotes(later, words)).hasSize(times);
    assertThat(copies(tree)).noneMatch(copy -> removedWords(copy).contains(words));
    assertThat(references(shown(tree, provision)))
        .filteredOn(reference -> target(reference).equals("#" + note))
        .isNotEmpty();
  }

  private static List<Difference> differences(Element earlier, Element later) {
    return Comparing.keptDifferences(DIFFER, earlier, later).differences();
  }

  /**
   * Returns the first element {@code eId} of {@code tree} that the later text has, as the page
   * gives it the id {@code eId}.
   */
  private static Element shown(Element tree, String eId) {
    return later(tree)
        .filter(element -> element.attribute(MarkAttribute.NOTE_ID) == null)
        .filter(element -> eId.equals(element.attribute(AttributeName.E_ID)))
        .findFirst()
        .orElseThrow();
  }

  /** Returns the elements of {@code tree} outside the pieces that come from the earlier text. */
  private static Stream<Element> later(Element element) {
    if (omitsIds(element)) {
      return Stream.empty();
    }
    return Stream.concat(
        Stream.of(element), element.children().stream().flatMap(FootnotesInPositionTest::later));
  }

  /** The page gives no element in these pieces the id of its eId. */
  private static boolean omitsIds(Element element) {
    return element.attribute(MarkAttribute.EARLIER) != null
        || element.attribute(MarkAttribute.NOTES) != null;
  }

  /** Returns the ids that the page gives the footnotes of {@code tree}, in order. */
  private static List<String> ids(Element tree) {
    var ids = new ArrayList<String>();
    collectIds(tree, false, ids);
    return ids;
  }

  private static void collectIds(Element element, boolean omitted, List<String> ids) {
    var omit = omitted || omitsIds(element);
    if (element.name() == FOOTNOTE) {
      var id = element.attribute(MarkAttribute.NOTE_ID);
      if (id == null && !omit) {
        id = element.attribute(AttributeName.E_ID);
      }
      if (id != null) {
        ids.add(id);
      }
    }
    element.children().forEach(child -> collectIds(child, omit, ids));
  }

  /** Returns each footnote of {@code tree} by the id that the page gives it: the first one. */
  private static Map<String, Element> anchors(Element tree) {
    var anchors = new TreeMap<String, Element>();
    later(tree)
        .filter(element -> element.name() == FOOTNOTE)
        .forEach(note -> anchors.putIfAbsent(anchor(note), note));
    elements(tree)
        .filter(FootnotesInPositionTest::copy)
        .forEach(note -> anchors.putIfAbsent(anchor(note), note));
    return anchors;
  }

  private static String anchor(Element footnote) {
    return Objects.requireNonNullElse(
        footnote.attribute(MarkAttribute.NOTE_ID),
        Objects.requireNonNull(footnote.attribute(AttributeName.E_ID)));
  }

  private static List<Element> footnotes(Element element) {
    return elements(element).filter(child -> child.name() == FOOTNOTE).toList();
  }

  private static List<Element> footnotes(Element element, String words) {
    return footnotes(element).stream().filter(note -> said(note).equals(words)).toList();
  }

  /** Returns the footnotes of {@code text} outside its kept deletions. */
  private static List<Element> liveFootnotes(Element text) {
    var found = new ArrayList<Element>();
    collectLive(text, found);
    return found;
  }

  private static void collectLive(Element element, List<Element> found) {
    if (element.name() == DELETED) {
      return;
    }
    if (element.name() == FOOTNOTE && element.attribute(AttributeName.E_ID) != null) {
      found.add(element);
    }
    element.children().forEach(child -> collectLive(child, found));
  }

  private static List<Element> copies(Element tree) {
    return elements(tree).filter(FootnotesInPositionTest::copy).toList();
  }

  private static boolean copy(Element footnote) {
    var id = footnote.attribute(MarkAttribute.NOTE_ID);
    return id != null && id.startsWith(COPY);
  }

  private static List<Element> references(Element element) {
    return elements(element).filter(child -> child.name() == ElementName.FOOTNOTE_REF).toList();
  }

  /** Returns where the page links {@code reference}. */
  private static String target(Element reference) {
    return Objects.requireNonNullElse(
        reference.attribute(MarkAttribute.NOTE_HREF),
        Objects.requireNonNull(reference.attribute(AttributeName.HREF)));
  }

  private static boolean inserted(Element footnoteOrReference) {
    return footnoteOrReference.attribute(OnlyIn.KEY) == OnlyIn.LATER;
  }

  private static Stream<Element> edits(Element element) {
    return elements(element).filter(child -> child.name() == Mark.INS || child.name() == Mark.DEL);
  }

  /** Returns what a footnote says, without removed words. */
  private static String said(Element footnote) {
    return WORDING.joined(without(footnote, Mark.DEL));
  }

  /** Returns what a removed footnote said, without inserted words. */
  private static String removedWords(Element footnote) {
    return WORDING.joined(without(footnote, Mark.INS));
  }

  private static Element without(Element element, Mark name) {
    return Differ.copy(
        element,
        element.children().stream()
            .filter(child -> child.name() != name)
            .map(child -> without(child, name))
            .toList());
  }

  private static Map<String, Long> counted(List<Element> notes, Function<Element, String> words) {
    return notes.stream()
        .collect(Collectors.groupingBy(words, TreeMap::new, Collectors.counting()));
  }

  /** Returns the name of the element before each inserted reference in {@code element}. */
  private static List<String> beforeInsertedReferences(Element element) {
    var names = new ArrayList<String>();
    var children = element.children();
    for (int i = 0; i < children.size(); i++) {
      var child = children.get(i);
      if (child.name() == ElementName.FOOTNOTE_REF && inserted(child)) {
        names.add(i == 0 ? "" : children.get(i - 1).name().value());
      }
      names.addAll(beforeInsertedReferences(child));
    }
    return names;
  }

  private static Stream<Element> elements(Element element) {
    return Stream.concat(
        Stream.of(element), element.children().stream().flatMap(FootnotesInPositionTest::elements));
  }
}
