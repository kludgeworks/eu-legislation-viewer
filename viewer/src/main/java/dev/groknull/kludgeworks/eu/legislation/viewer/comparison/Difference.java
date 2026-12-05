// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import io.soabase.recordbuilder.core.RecordBuilder;
import java.util.List;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * A subdivision that differs between two texts, as the Differences view shows it. It is a
 * provision, or a citation or a recital.
 *
 * <p>Each text has the subdivision as an occurrence, known by its eId. The occurrence is inserted,
 * deleted, or its own wording changed. Its own wording is its num, heading and blocks. The wording
 * of the occurrences in it is not part of it, because those occurrences differ on their own. An
 * inserted or deleted occurrence is one difference together with its occurrences, not one
 * difference for each occurrence.
 *
 * <p>The difference is shown as legal-text with its edits. Its inserted words are in {@code
 * diff:ins}, and its deleted words are in {@code diff:del}. These edits are only around text
 * ({@code t} and {@code number}). Thus each element keeps the parent that it has in the text, and
 * renders as it reads.
 *
 * <ul>
 *   <li>A changed occurrence shows only its own content, from the later text. The words of the
 *       earlier text show as deleted where they stood.
 *   <li>An inserted occurrence shows whole, with every word inserted.
 *   <li>A deleted occurrence shows whole, as the earlier text had it, with every word deleted.
 * </ul>
 *
 * @param eId the eId of the occurrence
 * @param kind how it differs
 * @param occurrence the occurrence as a fold names it, as the later text has it. For a deleted
 *     occurrence, as the earlier text has it. The Differences view uses this when it folds the
 *     occurrence with others that an act filter leaves out.
 * @param shown the occurrence as the view shows it, with its edits. As the store keeps it ({@link
 *     #kept}), cut down: for an annex inserted whole ({@code whole} is not null), only its opening,
 *     its num and its headings; for any other occurrence, with the rows of its tables that are the
 *     same in both texts folded. {@link Comparisons#difference} gives it whole.
 * @param inserted how many words it has inserted
 * @param deleted how many words it has deleted
 * @param parent the eId of the occurrence that it is in. Null for an outermost occurrence.
 * @param list the list that the occurrence is an item of, as the text has it but without its items.
 *     Thus the occurrence is shown as Read lays it out, with its number hanging beside its text.
 *     Null if the occurrence is in no list.
 * @param section the eId of the occurrence with a rank that it is in, as the outline of the text
 *     nests them. For example, {@code anx/pnt_8.1.2} for {@code anx/pnt_8.1.2.3/pnt_c}. It is the
 *     occurrence itself if the occurrence has a rank, except for a deleted occurrence that the
 *     later text keeps as a kept deletion: its section is that of the later occurrence that holds
 *     it. Null if it is in no such occurrence.
 * @param lead the opening of the occurrence that it is in: its num, heading and first block,
 *     without edits. Null for an outermost occurrence.
 * @param context what the later text has before this difference and after the previous one, in
 *     order. For the first difference, it starts at the start of the text. It holds the opening of
 *     each occurrence with differences that it enters, and the folded occurrences that are the same
 *     in both texts. The contexts and the closing of the comparison hold each occurrence of the
 *     later text once, except the occurrences that differ.
 * @param tags the tags that tell which acts put the occurrence in its form in the later text, and
 *     how.
 *     <ul>
 *       <li>Usually these are the tags on the own content of the occurrence in the later text. A
 *           deleted occurrence that the text keeps in it is not its own content.
 *       <li>If it has none, these are the tags on the nearest occurrence that it is in that an act
 *           put in its form whole.
 *       <li>For a deleted occurrence, these are the tags of the act that deleted it. This is the
 *           tag of the deletion under which the later text keeps it, a kept deletion. If there is
 *           none, it is the tag of the occurrence that it was in that an act replaced whole,
 *           without it.
 *     </ul>
 *     Empty if none of these applies.
 * @param earlierTags the same as {@code tags}, in the earlier text. Empty for an inserted
 *     occurrence.
 * @param whole the size of an annex inserted whole, if the store keeps the annex apart from the
 *     comparison. Then {@code shown} is only its opening, and {@link Comparisons#difference} gives
 *     it whole. Null if {@code shown} is the whole occurrence.
 * @param stands where a deleted occurrence stands in the later text, which does not have it: where
 *     it stood in the earlier text (the rule deleted-text-stands-where-it-was). Null for an
 *     inserted or changed occurrence, and for a deleted occurrence that stands at the end of the
 *     text.
 */
@ValueObject
@RecordBuilder
public record Difference(
    String eId,
    Kind kind,
    Sibling occurrence,
    Element shown,
    int inserted,
    int deleted,
    @Nullable String parent,
    @Nullable Element list,
    @Nullable String section,
    @Nullable Element lead,
    List<Context> context,
    List<Tag> tags,
    List<Tag> earlierTags,
    @Nullable Whole whole,
    @Nullable Standing stands,
    List<Table> tables) {

  /** The children of an annex that are its opening, as {@link #kept} keeps them. */
  private static final Set<String> OPENING = Set.of("tag", "num", "heading", "subheading");

  public Difference {
    context = List.copyOf(context);
    tags = List.copyOf(tags);
    earlierTags = List.copyOf(earlierTags);
    tables = List.copyOf(tables);
  }

  /** Returns a difference with no per-table cell detail. */
  public Difference(
      String eId,
      Kind kind,
      Sibling occurrence,
      Element shown,
      int inserted,
      int deleted,
      @Nullable String parent,
      @Nullable Element list,
      @Nullable String section,
      @Nullable Element lead,
      List<Context> context,
      List<Tag> tags,
      List<Tag> earlierTags,
      @Nullable Whole whole,
      @Nullable Standing stands) {
    this(
        eId,
        kind,
        occurrence,
        shown,
        inserted,
        deleted,
        parent,
        list,
        section,
        lead,
        context,
        tags,
        earlierTags,
        whole,
        stands,
        List.of());
  }

  /**
   * Returns whether it is an annex inserted whole. The views fold such an annex to its size, and
   * load it when the reader opens the fold. The store keeps it apart from the comparison, because
   * one annex can be tens of MB.
   */
  public boolean annexInserted() {
    return kind == Kind.INSERTED && "annex".equals(occurrence.kind());
  }

  /**
   * Returns what happened to its occurrence, where the data names no act for it ({@link
   * WhoMadeAChange#modificationWithoutAnAct}).
   */
  public Modification modificationWithoutAnAct() {
    return WhoMadeAChange.modificationWithoutAnAct(kind);
  }

  /**
   * Returns this difference as the store keeps it in the comparison. Its shown occurrence is cut
   * down, and the store keeps the whole one apart:
   *
   * <ul>
   *   <li>An annex inserted whole has only its opening, and its size.
   *   <li>Any other occurrence has the runs of rows in its tables that are the same in both texts
   *       folded ({@link RowFolds}).
   * </ul>
   *
   * Returns it as it is if neither cuts it down, or if it is kept so already.
   */
  public Difference kept() {
    if (whole != null) {
      return this;
    }
    if (annexInserted()) {
      var opening =
          new Element(
              shown.name(),
              shown.attributes(),
              shown.children().stream().filter(child -> OPENING.contains(child.name())).toList(),
              shown.text());
      return DifferenceBuilder.builder(this).shown(opening).whole(Whole.of(shown)).build();
    }
    var folded = RowFolds.of(shown);
    return folded.equals(shown) ? this : DifferenceBuilder.builder(this).shown(folded).build();
  }

  /**
   * Returns whether its occurrence holds the occurrence {@code eId} in the text: {@code eId} is in
   * it by its eId, or its shown occurrence has an occurrence of that eId. An article is numbered
   * across the act, so its eId does not start with its chapter's: Article 22b of 767/2008 is
   * art_22b in the chapter cpt_IIIa. An annex inserted whole keeps only its opening ({@link
   * #kept}), but the eIds of its occurrences start with its own.
   */
  public boolean holds(String eId) {
    return eId.startsWith(this.eId + "/") || has(shown, eId);
  }

  private static boolean has(Element element, String eId) {
    for (var child : element.children()) {
      if (eId.equals(child.attribute("eId")) || has(child, eId)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns the size of its occurrence: from {@code whole} if the store keeps the occurrence apart,
   * or counted in {@code shown}.
   */
  public Whole size() {
    return whole == null ? Whole.of(shown) : whole;
  }

  /**
   * The size of an occurrence, as a fold says it. For example, "56 provisions · 1,234 words".
   *
   * @param occurrences how many occurrences are in it, at any depth
   * @param words how many words its text has
   */
  @ValueObject
  public record Whole(long occurrences, long words) {

    /** Returns the size of {@code occurrence}. */
    public static Whole of(Element occurrence) {
      return new Whole(occurrences(occurrence), words(occurrence));
    }

    private static long occurrences(Element element) {
      return element.children().stream()
          .mapToLong(child -> (child.name().equals("occurrence") ? 1 : 0) + occurrences(child))
          .sum();
    }

    private static long words(Element element) {
      var text = element.name().equals("t") ? element.attribute("v") : null;
      var own = text == null || text.isBlank() ? 0 : text.strip().split("\\s+").length;
      return own + element.children().stream().mapToLong(Whole::words).sum();
    }
  }

  /**
   * Where a deleted occurrence stands among the occurrences of the later text: beside one of them.
   *
   * @param eId the eId of the occurrence of the later text that it stands beside
   * @param after whether it stands after that occurrence, with the occurrences in it, or before it
   */
  @ValueObject
  public record Standing(String eId, boolean after) {}

  /** How a provision differs. */
  public enum Kind {
    /** Only in the later text. */
    INSERTED,
    /** Only in the earlier text. */
    DELETED,
    /** In both texts, with its wording changed. */
    CHANGED
  }

  /**
   * What the later text has between two differences, as the Differences view sets it out. It is one
   * of these:
   *
   * <ul>
   *   <li>the opening of an occurrence that holds differences, where the differences enter it
   *   <li>a folded run of occurrences in one occurrence that are the same in both texts, each with
   *       its own occurrences
   * </ul>
   *
   * @param occurrences the folded occurrences, in order. For an opening, only the opened
   *     occurrence.
   * @param parent the eId of the occurrence that they are in. Null for outermost occurrences.
   * @param opening the opening of the opened occurrence: its num, heading and first block. Null for
   *     a fold.
   */
  @ValueObject
  public record Context(
      List<Sibling> occurrences, @Nullable String parent, @Nullable Element opening) {
    public Context {
      occurrences = List.copyOf(occurrences);
    }
  }

  /**
   * An occurrence as a fold names it. For example, "Points (a) and (b)".
   *
   * @param eId its eId
   * @param kind its kind, as legal-text has it. For example, article, point or level.
   * @param num its num, as written. For example, "(a)" or "8.1.2.3". Empty for an occurrence
   *     without one.
   */
  @ValueObject
  public record Sibling(String eId, String kind, String num) {}

  /**
   * A tag on the content of an occurrence, as the consolidation has it. For example, ▼M20. The
   * converter keeps the tag as {@code tag}, {@code changed} or {@code deleted}. The tag names the
   * act that put the content in its form there, and its modification.
   *
   * @param act the CELEX of the amending act. For example, 32026R0449.
   * @param modification what the act did, as legal-text has it: replaced, inserted, deleted or
   *     renumbered
   * @param in the eId of the enclosing occurrence that the act put in its form whole, if the
   *     occurrence has no tag of its own. For example, 2019/103 replaced section 11.1 with its
   *     points. Null for a tag of the occurrence itself.
   */
  @ValueObject
  public record Tag(String act, Modification modification, @Nullable String in) {}

  /** How a cell or row of a table changed. */
  public enum CellChange {
    /** A cell's wording changed, or a column cell was added or removed in an existing row. */
    CELL,
    /** A blank cell gained a value, or a valued cell became blank. */
    VALUE,
    /** A whole row was inserted or deleted. */
    WHOLE_ROW
  }

  /**
   * One differing table in a changed occurrence, with its differing rows in order.
   *
   * @param index 0-based table index in the later occurrence ({@code -1} if deleted whole)
   * @param earlierIndex 0-based table index in the earlier occurrence ({@code -1} if inserted
   *     whole)
   * @param standingBefore for a deleted table, the later table index before which it stood ({@code
   *     -1} otherwise)
   * @param tags tags on the table element itself in the later text (or earlier text if deleted)
   * @param rows rows that changed, were inserted whole, or were deleted whole
   */
  @ValueObject
  public record Table(
      int index, int earlierIndex, int standingBefore, List<Tag> tags, List<TableRow> rows) {
    public Table {
      tags = List.copyOf(tags);
      rows = List.copyOf(rows);
    }

    /**
     * Returns the id prefix of a row in this table ({@code t{n}-r{r}} or {@code del-t{n}-r{r}}).
     */
    public String rowId(TableRow row) {
      return row.kind() == Kind.DELETED
          ? "del-t" + earlierIndex + "-r" + row.earlierRow()
          : "t" + index + "-r" + row.row();
    }

    /** Returns the cell id of {@code cell} in {@code row}. */
    public String cellId(TableRow row, TableCell cell) {
      return row.kind() == Kind.DELETED || cell.kind() == Kind.DELETED
          ? "del-t" + earlierIndex + "-r" + row.earlierRow() + "-c" + cell.earlierCell()
          : "t" + index + "-r" + row.row() + "-c" + cell.cell();
    }
  }

  /**
   * Compact summary of the differing tables of one occurrence in a comparison, kept separately from
   * the full shown occurrences so step attribution can trace cell positions across steps without
   * deserializing the whole comparison.
   *
   * @param tags the tags of the occurrence outside its tables, or else those of the nearest
   *     occurrence around it: a cell without tags of its own falls back to them
   */
  @ValueObject
  public record OccurrenceTables(String eId, Kind kind, List<Tag> tags, List<Table> tables) {
    public OccurrenceTables {
      tags = List.copyOf(tags);
      tables = List.copyOf(tables);
    }
  }

  /**
   * One differing row of a table. Unchanged rows are omitted; their earlier index is implied by the
   * cumulative insertions and deletions before them.
   *
   * @param row 0-based {@code tr} index in the later table ({@code -1} if deleted)
   * @param earlierRow 0-based {@code tr} index in the earlier table ({@code -1} if inserted)
   * @param kind how the row differs ({@code CHANGED}, {@code INSERTED} whole, {@code DELETED}
   *     whole)
   * @param standingBefore for a deleted row, the 0-based {@code tr} index in the later table before
   *     which it stood ({@code -1} otherwise)
   * @param tags tags directly on the {@code tr} in the later text (or earlier text if deleted)
   * @param earlierTags tags directly on the {@code tr} in the earlier text
   * @param cells differing cells of a {@code CHANGED} row, or all cells of an {@code INSERTED} or
   *     {@code DELETED} row that hold content or tags
   */
  @ValueObject
  public record TableRow(
      int row,
      int earlierRow,
      Kind kind,
      int standingBefore,
      List<Tag> tags,
      List<Tag> earlierTags,
      List<TableCell> cells) {
    public TableRow {
      tags = List.copyOf(tags);
      earlierTags = List.copyOf(earlierTags);
      cells = List.copyOf(cells);
    }
  }

  /**
   * One differing or tracked cell in a differing row.
   *
   * @param cell 0-based cell index within the {@code tr} in the later text ({@code -1} if deleted)
   * @param earlierCell 0-based cell index within the {@code tr} in the earlier text ({@code -1} if
   *     inserted)
   * @param kind how the cell differs within the row
   * @param change whether it is a cell change, a blank-to-value / value-to-blank change, or part of
   *     a whole row
   * @param column resolved column header wording from {@code tr[header="true"]}, or null if none
   * @param tags local tags inside the cell in the later text (or earlier text if deleted)
   * @param earlierTags local tags inside the cell in the earlier text
   */
  @ValueObject
  public record TableCell(
      int cell,
      int earlierCell,
      int standingBefore,
      Kind kind,
      CellChange change,
      @Nullable String column,
      List<Tag> tags,
      List<Tag> earlierTags) {
    public TableCell {
      tags = List.copyOf(tags);
      earlierTags = List.copyOf(earlierTags);
    }
  }

  /**
   * Returns whether this changed occurrence also has edited text outside the rows of its tables
   * (for example in its num, heading, paragraphs, footnotes or the caption of a table).
   */
  public boolean proseEdited() {
    return kind == Kind.CHANGED && hasEditOutsideTable(shown);
  }

  private static boolean hasEditOutsideTable(Element element) {
    if ("table".equals(element.name())) {
      // The rows of a table have lines of their own. Its caption is words of the occurrence.
      return element.children().stream()
          .filter(child -> !isRows(child))
          .anyMatch(Difference::hasEditOutsideTable);
    }
    var name = element.name();
    if ("diff:ins".equals(name) || "diff:del".equals(name)) {
      return true;
    }
    for (var child : element.children()) {
      if (hasEditOutsideTable(child)) {
        return true;
      }
    }
    return false;
  }

  /** Returns whether {@code element} is a row or a group of rows of a table. */
  public static boolean isRows(Element element) {
    return "tr".equals(element.name()) || "rowGroup".equals(element.name());
  }
}
