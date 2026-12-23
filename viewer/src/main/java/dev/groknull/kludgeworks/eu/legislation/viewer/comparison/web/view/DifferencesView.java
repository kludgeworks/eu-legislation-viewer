// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Context;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * The Differences view of a comparison.
 *
 * <p>It shows only the provisions that differ, in the order of the later text. Each is numbered and
 * has a sidenote that says what happened to it. Between them, it shows each other occurrence of the
 * later text once:
 *
 * <ul>
 *   <li>The opening of an occurrence that holds differences shows as context, where the differences
 *       enter it.
 *   <li>The occurrences that are the same in both texts are folded, one fold for each run in one
 *       occurrence. For example, "Points (a) and (b) — no differences".
 * </ul>
 *
 * @param count how many provisions differ, for example "6 provisions differ"
 * @param passages what the view shows, in order
 * @param numbers the numbers of the differences, for the pager
 */
public record DifferencesView(Message count, List<Passage> passages, List<Integer> numbers) {

  private static final String COUNT = "count";
  private static final String KIND = "kind";
  private static final String NUM = "num";
  private static final String FIRST = "first";
  private static final String LAST = "last";

  /** The key of a name that is data only: a num with a word of its own, for example "Article 2". */
  private static final String NAME = "provision.named";

  /** The key of the name of one provision: the noun of its kind and its num. */
  private static final String ONE = "provision.one";

  /** The key of a run from one provision to another, each with its own name. */
  private static final String RANGE = "provision.range";

  /** A letter or digit in a num. A num that is only a mark, for example "—" or "•", has none. */
  private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]");

  /**
   * The eId of an occurrence in a numbered point. For example, {@code anx/pnt_11.2.7/pnt_b} is in
   * 11.2.7.
   */
  private static final Pattern IN_POINT = Pattern.compile("pnt_(\\d+(?:\\.\\d+)*)/[^/]+$");

  /**
   * A num with a word of its own, and what follows the word. For example, "Article 2", "CHAPTER
   * III" or "ANNEX I".
   */
  private static final Pattern NAMED = Pattern.compile("(\\p{L}{2,}) (.+)");

  public DifferencesView {
    passages = List.copyOf(passages);
    numbers = List.copyOf(numbers);
  }

  /**
   * Returns the Differences view of {@code comparison}.
   *
   * <ul>
   *   <li>The occurrences that are the same in both texts are folded with the occurrences around
   *       them.
   *   <li>An occurrence is folded once, with its occurrences.
   *   <li>An occurrence that holds a difference shows only its opening.
   * </ul>
   *
   * @param whatHappened what happened to the occurrence of a difference of each kind, where the
   *     data names no act for it
   */
  public static DifferencesView of(
      Comparison comparison, Function<Difference.Kind, Modification> whatHappened) {
    var differences = comparison.differences();
    var passages = new ArrayList<Passage>();
    var numbers = new ArrayList<Integer>();
    var next = new NextFold(passages);
    // The occurrences whose opening the view shows: a lead, or a difference.
    var opened = new HashSet<String>();
    for (var difference : differences) {
      place(difference.before().context(), differences, next, opened);
      next.fold();
      var number = numbers.size() + 1;
      numbers.add(number);
      passages.add(new Shown(number, difference, label(whatHappened.apply(difference.kind()))));
      opened.add(difference.eId());
    }
    place(comparison.closing(), differences, next, opened);
    next.fold();
    return new DifferencesView(count(differences.size()), passages, numbers);
  }

  /**
   * Places {@code context} in the view.
   *
   * <ul>
   *   <li>The opening of an occurrence that holds a difference becomes a lead.
   *   <li>The occurrences that are the same in both texts wait to be folded.
   * </ul>
   */
  private static void place(
      List<Context> context, List<Difference> differences, NextFold next, Set<String> opened) {
    for (var each : context) {
      var opening = each.opening();
      if (opening != null && holds(differences, each.occurrences().getFirst().eId())) {
        next.fold();
        next.passages.add(new Lead(opening));
        opened.add(each.occurrences().getFirst().eId());
      } else {
        next.add(each.occurrences(), each.parent());
      }
    }
  }

  /** Returns whether one of {@code differences} is in the occurrence {@code eId}. */
  private static boolean holds(List<Difference> differences, String eId) {
    return differences.stream().anyMatch(d -> d.eId().startsWith(eId + "/"));
  }

  /**
   * The occurrences that wait to be folded, in order, each once. The occurrences that are the same
   * in both texts and in one occurrence get a fold of their own.
   */
  private static final class NextFold {
    private final List<Passage> passages;
    private final List<Sibling> occurrences = new ArrayList<>();
    private final Set<String> eIds = new HashSet<>();
    private final Set<@Nullable String> parents = new HashSet<>();

    NextFold(List<Passage> passages) {
      this.passages = passages;
    }

    /**
     * Adds {@code siblings} in {@code parent}. It skips a sibling that is already waiting, or that
     * is in an occurrence that is waiting. If the waiting occurrences are the same in both texts
     * and in another occurrence, it folds them first.
     */
    void add(List<Sibling> siblings, @Nullable String parent) {
      if (!parents.isEmpty() && !parents.contains(parent)) {
        fold();
      }
      for (var sibling : siblings) {
        if (!in(sibling.eId())) {
          occurrences.add(sibling);
          eIds.add(sibling.eId());
          parents.add(parent);
        }
      }
    }

    /** Returns whether the occurrence {@code eId}, or an occurrence that it is in, is waiting. */
    private boolean in(String eId) {
      for (var at = eId; ; at = at.substring(0, at.lastIndexOf('/'))) {
        if (eIds.contains(at)) {
          return true;
        }
        if (at.indexOf('/') < 0) {
          return false;
        }
      }
    }

    /**
     * Adds the fold of the waiting occurrences after the passages, and empties them. Does nothing
     * if no occurrences are waiting.
     */
    void fold() {
      if (occurrences.isEmpty()) {
        return;
      }
      passages.add(new Fold(DifferencesView.fold(occurrences), occurrences));
      occurrences.clear();
      eIds.clear();
      parents.clear();
    }
  }

  private static Message count(int differences) {
    return Message.of("differences.count").with(COUNT, differences);
  }

  /**
   * Returns what happened to a difference: "Inserted", "Deleted" or "Amended". The sidenote shows
   * it only when no act is known to have made it; the line of the act says it otherwise.
   */
  static Message label(Modification whatHappened) {
    return Message.of("modification.first").with("modification", whatHappened);
  }

  /**
   * Returns the label of a fold of {@code siblings}, made from the nums and the kind of the
   * occurrences.
   *
   * <ul>
   *   <li>A num that has its own word gets the noun of its kind from the bundle, and the noun
   *       appears once. The text has "ANNEX I" and "ANNEX II", and the label is "Annexes I and II".
   *       The kind is the code in the eId ({@link ProvisionKind#coded}). The label does not make a
   *       plural of a word of the legal text.
   *   <li>Where the eId has no code for the word, each end keeps the word of the text. For example,
   *       "Attachment 1-A and Attachment 1-B".
   *   <li>Other nums follow the noun of their kind. For example, "Point (a)", "Points (a) and (b)"
   *       or "Paragraphs 2. to 4.".
   *   <li>Occurrences with no num, or with only a mark such as the dash of an indent, are named by
   *       their positions, as the Joint Practical Guide does. For example, "First and second
   *       subparagraphs" or "Second to fourth indents". Without positions, they are counted: "2
   *       indents".
   *   <li>If only some occurrences have a num, the label names the first and the last of those and
   *       counts all the occurrences. For example, "Points 1. to 8.1.2.2 (429 provisions)".
   *   <li>If the first and the last are of different kinds, each has its own noun. For example,
   *       "Attachment 1-A to point 6.1.2".
   * </ul>
   */
  static Message fold(List<Sibling> siblings) {
    var first = siblings.getFirst();
    var last = siblings.getLast();
    var count = siblings.size();
    var kind = ProvisionKind.of(first.kind());
    if (siblings.stream().noneMatch(sibling -> WORD.matcher(sibling.num()).find())) {
      return Positions.spelled(siblings, kind.noun(count))
          .orElseGet(() ->
              Message.of("provision.run.counted").with(COUNT, count).with(KIND, kind.noun(count)));
    }
    if (siblings.stream().anyMatch(sibling -> !WORD.matcher(sibling.num()).find())) {
      return span(siblings);
    }
    if (!sort(first).equals(sort(last))) {
      return mixed(first, last);
    }
    var named = siblings.stream().map(sibling -> NAMED.matcher(sibling.num())).toList();
    if (named.stream().allMatch(Matcher::matches)
        && named.stream().map(m -> m.group(1)).distinct().count() == 1) {
      var coded = ProvisionKind.coded(first.eId());
      if (coded.isEmpty()) {
        return count == 1
            ? Message.of(NAME).with("name", first.num())
            : Message.of("provision.names")
                .with(COUNT, count)
                .with(FIRST, named(first, true, false))
                .with(LAST, named(last, true, false));
      }
      return count == 1
          ? Message.of(ONE)
              .with(KIND, coded.orElseThrow().first(1))
              .with(NUM, named.getFirst().group(2))
          : Message.of("provision.run")
              .with(COUNT, count)
              .with(KIND, coded.orElseThrow().first(count))
              .with(FIRST, named.getFirst().group(2))
              .with(LAST, named.getLast().group(2));
    }
    return count == 1
        ? Message.of(ONE).with(KIND, kind.first(1)).with(NUM, first.num())
        : Message.of("provision.run")
            .with(COUNT, count)
            .with(KIND, kind.first(count))
            .with(FIRST, first.num())
            .with(LAST, last.num());
  }

  /**
   * Returns the label of a fold of occurrences that crosses occurrences. It names the first and the
   * last occurrence with a num, and tells how many occurrences there are. For example, "Points
   * 11.1.3 to 11.2.7(b) (21 provisions)".
   *
   * <ul>
   *   <li>A point is cited with the point that it is in, because its num alone does not tell which
   *       point it is.
   *   <li>If no occurrence has a num, the label only counts the occurrences. For example, "3
   *       provisions".
   * </ul>
   */
  static Message span(List<Sibling> occurrences) {
    var numbered =
        occurrences.stream().filter(occurrence -> WORD.matcher(occurrence.num()).find()).toList();
    var count = Message.of("provisions.count").with(COUNT, occurrences.size());
    if (numbered.isEmpty()) {
      return count;
    }
    var first = numbered.getFirst();
    var last = numbered.getLast();
    if (!sort(first).equals(sort(last))) {
      return counted(mixed(first, last), count);
    }
    var word = NAMED.matcher(first.num());
    if (word.matches()) {
      var coded = ProvisionKind.coded(first.eId());
      if (coded.isEmpty()) {
        return counted(
            numbered.size() == 1
                ? Message.of(NAME).with("name", cited(first))
                : Message.of(RANGE).with(FIRST, cited(first)).with(LAST, cited(last)),
            count);
      }
      var end = NAMED.matcher(last.num());
      return counted(
          numbered.size() == 1 || !end.matches()
              ? Message.of(ONE).with(KIND, coded.orElseThrow().first(1)).with(NUM, word.group(2))
              : Message.of("provision.across")
                  .with(KIND, coded.orElseThrow().first(numbered.size()))
                  .with(FIRST, word.group(2))
                  .with(LAST, end.group(2)),
          count);
    }
    var kind = ProvisionKind.of(first.kind());
    return counted(
        numbered.size() == 1
            ? Message.of(ONE).with(KIND, kind.first(1)).with(NUM, cited(first))
            : Message.of("provision.across")
                .with(KIND, kind.first(numbered.size()))
                .with(FIRST, cited(first))
                .with(LAST, cited(last)),
        count);
  }

  /** Returns {@code provisions} with their count after them: "Point 1. (3 provisions)". */
  private static Message counted(Message provisions, Message count) {
    return Message.of("provision.span").with("provisions", provisions).with(COUNT, count);
  }

  /**
   * Returns the sort of {@code occurrence}, as a label names it. If its num has a word of its own,
   * the sort is the kind that its eId has the code of, for example an annex. Where the eId has no
   * such code, the sort is the word, for example "ATTACHMENT". If the num has no word, the sort is
   * its kind, for example a point.
   */
  private static String sort(Sibling occurrence) {
    var named = NAMED.matcher(occurrence.num());
    return named.matches()
        ? ProvisionKind.coded(occurrence.eId())
            .map(ProvisionKind::name)
            .orElseGet(() -> named.group(1).toUpperCase(Locale.ROOT))
        : ProvisionKind.of(occurrence.kind()).name();
  }

  /**
   * Returns the label of a run from {@code first} to {@code last}, which are occurrences of
   * different sorts. Each is named by its own sort. For example, "Attachment 1-A to point 6.1.2".
   */
  private static Message mixed(Sibling first, Sibling last) {
    return Message.of(RANGE)
        .with(FIRST, named(first, true, false))
        .with(LAST, named(last, false, false));
  }

  /**
   * Returns {@code occurrence} named by its sort. For example, "Attachment 1-A", "Point 6.1.2" or
   * "Point 11.2.7(b)".
   *
   * @param first whether the name is the first word of a label. If not, it starts with a small
   *     letter: "point 6.1.2".
   * @param stripped whether the name leaves out the full stop that a num can end with in the text.
   *     For example, "Point 1.0.6" for the num "1.0.6.".
   */
  private static Message named(Sibling occurrence, boolean first, boolean stripped) {
    var named = NAMED.matcher(occurrence.num());
    var coded = ProvisionKind.coded(occurrence.eId());
    if (named.matches() && coded.isPresent()) {
      var num = named.group(2);
      return Message.of(ONE)
          .with(KIND, first ? coded.orElseThrow().first(1) : coded.orElseThrow().noun(1))
          .with(NUM, stripped ? stripped(num) : num);
    }
    if (named.matches()) {
      // The eId has no code for the word, for example "ATTACHMENT". The name keeps the word of
      // the legal text. Only its case changes.
      var word = named.group(1);
      var start = first ? word.substring(0, 1) : word.substring(0, 1).toLowerCase(Locale.ROOT);
      var name = start + word.substring(1).toLowerCase(Locale.ROOT) + " " + named.group(2);
      return Message.of(NAME).with("name", stripped ? stripped(name) : name);
    }
    var kind = ProvisionKind.of(occurrence.kind());
    var num = cited(occurrence);
    return Message.of(ONE)
        .with(KIND, first ? kind.first(1) : kind.noun(1))
        .with(NUM, stripped ? stripped(num) : num);
  }

  /** Returns {@code num} without the full stop that it ends with in the text, if it has one. */
  private static String stripped(String num) {
    return num.endsWith(".") ? num.substring(0, num.length() - 1) : num;
  }

  /** The kinds of occurrence that an eId numbers. The bundle names each. */
  private enum Numbered {
    ARTICLE("art_"),
    ANNEX("anx_"),
    APPENDIX("app_"),
    ATTACHMENT("level_ATTACHMENT-"),
    POINT("pnt_"),
    PARAGRAPH("par_");

    /** The start of its segment in an eId, before the number. For example, {@code art_}. */
    private final String start;

    Numbered(String start) {
      this.start = start;
    }
  }

  /**
   * Returns where the occurrence {@code eId} is, by the nearest occurrence that it is in that has a
   * number in its eId. For example, "In Attachment 3-B" for {@code
   * anx/level_ATTACHMENT-3-B/level_1}. Returns "In the annex" for an occurrence of the one annex of
   * an act, and "A provision with no number" if no occurrence that it is in has a number.
   */
  static Message within(String eId) {
    var segments = List.of(eId.split("/"));
    for (var segment : segments.reversed().subList(1, segments.size())) {
      for (var each : Numbered.values()) {
        if (segment.startsWith(each.start)) {
          return Message.of("provision.within")
              .with(KIND, each)
              .with("number", segment.substring(each.start.length()));
        }
      }
    }
    return Message.of(
        segments.getFirst().equals("anx") && segments.size() > 1
            ? "provision.within.annex"
            : "provision.unnumbered");
  }

  /**
   * Returns the num of an occurrence. The num of a point follows the numbered point that it is in.
   * For example, "11.2.7(b)".
   */
  public static String cited(Sibling occurrence) {
    var in = IN_POINT.matcher(occurrence.eId());
    return occurrence.num().startsWith("(") && in.find()
        ? in.group(1) + occurrence.num()
        : occurrence.num();
  }

  /** What the view shows, in order. */
  public sealed interface Passage {}

  /**
   * Occurrences that stay folded until a reader asks for them. They are the same in both texts: the
   * neighbours of the difference after them, in the occurrence that they are in.
   *
   * @param label which occurrences they are. For example, "Points (a) and (b)".
   * @param occurrences its occurrences, as the later text has them, in order, each with the
   *     occurrences in it
   */
  public record Fold(Message label, List<Sibling> occurrences) implements Passage {
    public Fold {
      occurrences = List.copyOf(occurrences);
    }

    /**
     * Returns what its line says: its occurrences, and why they are folded. For example, "Points
     * (a) and (b) — no differences".
     */
    public Message said() {
      return Message.of("fold.same").with("provisions", label);
    }

    /**
     * Returns its occurrences beside the differences around it. These are its first and last
     * occurrences, or all its occurrences if it has three or fewer.
     */
    public List<Sibling> beside() {
      return occurrences.size() <= 3
          ? occurrences
          : List.of(occurrences.getFirst(), occurrences.getLast());
    }

    /**
     * Returns its occurrences except the first and the last, folded as this fold is. The first and
     * the last are the neighbours of the differences around it. Returns null if it has three
     * occurrences or fewer, because all of them are neighbours.
     */
    public @Nullable Fold between() {
      if (occurrences.size() <= 3) {
        return null;
      }
      var inner = occurrences.subList(1, occurrences.size() - 1);
      return new Fold(DifferencesView.fold(inner), inner);
    }

    /**
     * Returns the query that asks for its occurrences, from its first to its last, whatever their
     * number. For example, {@code first=anx%2Fpnt_8.1.2.3%2Fpnt_a&last=anx%2Fpnt_8.1.2.3%2Fpnt_b}.
     */
    public String query() {
      return CompareAddress.fold(occurrences.getFirst().eId(), occurrences.getLast().eId());
    }
  }

  /**
   * The opening of the occurrence that the differences after it are in, shown as context.
   *
   * @param occurrence its num, heading and first block
   */
  public record Lead(Element occurrence) implements Passage {}

  /**
   * A difference, numbered.
   *
   * @param number its number, from 1, as its mark and the pager show it. 0 where the difference
   *     shows without the others, and has no number.
   * @param difference the difference, with its occurrence as shown
   * @param label what happened to it: "Inserted", "Deleted" or "Amended"
   */
  public record Shown(int number, Difference difference, Message label) implements Passage {

    /**
     * Returns {@code difference} as it shows without the others, with no number.
     *
     * @param whatHappened what happened to its occurrence, where the data names no act for it
     */
    public static Shown alone(Difference difference, Modification whatHappened) {
      return new Shown(0, difference, DifferencesView.label(whatHappened));
    }

    /** Returns its kind, as its CSS class has it: inserted, deleted or changed. */
    public String kind() {
      return difference.kind().name().toLowerCase(Locale.ROOT);
    }

    /**
     * Returns its occurrence with its edits, as shown, in the list that it is an item of in the
     * text. Read lays it out in the same way, with its number hanging beside its text. Returns the
     * occurrence alone if it is in no list.
     */
    public Element occurrence() {
      var list = difference.where().list();
      var shown = difference.shown();
      return list == null
          ? shown
          : new Element(list.name(), list.attributes(), List.of(shown), list.text());
    }

    /**
     * Returns its occurrence with its edits, as shown, as {@link #occurrence} does, with the runs
     * of rows in its tables that are the same in both texts folded ({@link RowFoldLinks}). The
     * folds load their rows from {@link #fragment}.
     */
    public Element folded(CompareAddress page) {
      return RowFoldLinks.of(occurrence(), fragment(page));
    }

    /**
     * Returns its occurrence with its edits, as shown, without the list that it is an item of, with
     * the runs of rows in its tables that are the same in both texts folded ({@link RowFoldLinks}).
     * The Whole text writes it in place, in the list of the later text. The folds load their rows
     * from {@link #fragment}.
     */
    public Element foldedInPlace(CompareAddress page) {
      return RowFoldLinks.of(difference.shown(), fragment(page));
    }

    /**
     * Returns the address of the fragment with this difference alone, on the compare page {@code
     * page}. An annex inserted whole loads from it when the reader opens it.
     */
    public String fragment(CompareAddress page) {
      var id = DifferenceId.of(difference);
      return page.difference(id.eId(), id.deleted());
    }

    /**
     * Returns its occurrence as a list names it, where no text beside it tells the occurrence. This
     * is its own name ({@link #named}). An occurrence with no num is named by the nearest
     * occurrence that it is in that has a number in its eId. For example, "In Attachment 3-B" or
     * "In Article 5".
     */
    public Message place() {
      var named = named();
      return named != null ? named : DifferencesView.within(difference.eId());
    }

    /** Returns what happened to its occurrence, in one word: "Inserted", "Deleted" or "Changed". */
    public Message made() {
      return Message.of("difference.made").with(KIND, difference.kind());
    }

    /**
     * Returns its occurrence as a ledger cites it, for example "1.2.3.8". A point follows the point
     * that it is in, for example "1.2.3.5(e)".
     */
    public String cited() {
      return DifferencesView.cited(difference.occurrence());
    }

    /**
     * Returns its occurrence by its own kind, as the sidenote names it. For example, "Point
     * 8.1.2.3(c)" or "Article 2". A num may end with the full stop that it has in the text, for
     * example "1.0.6.": the name leaves it out. Returns null for an occurrence with no num, which
     * the text beside it shows.
     */
    public @Nullable Message named() {
      return difference.occurrence().num().isBlank()
          ? null
          : DifferencesView.named(difference.occurrence(), true, true);
    }

    /** Returns the size of its occurrence, as its fold says it. For example, "56 provisions". */
    public Message size() {
      return Message.of("provisions.count").with(COUNT, difference.size().occurrences());
    }
  }
}
