// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content.model;

import static dev.kludgeworks.eulaw.content.AttributeName.AMENDING_ACT;
import static dev.kludgeworks.eulaw.content.AttributeName.COLSPAN;
import static dev.kludgeworks.eulaw.content.AttributeName.COLUMNS;
import static dev.kludgeworks.eulaw.content.AttributeName.E_ID;
import static dev.kludgeworks.eulaw.content.AttributeName.HREF;
import static dev.kludgeworks.eulaw.content.AttributeName.MARKER;
import static dev.kludgeworks.eulaw.content.AttributeName.ROWSPAN;
import static dev.kludgeworks.eulaw.content.AttributeName.SRC;
import static dev.kludgeworks.eulaw.content.ElementName.CONTENT;
import static dev.kludgeworks.eulaw.content.ElementName.DESCRIPTION;
import static dev.kludgeworks.eulaw.content.ElementName.FOOTNOTE;
import static dev.kludgeworks.eulaw.content.ElementName.FOOTNOTE_REF;
import static dev.kludgeworks.eulaw.content.ElementName.LONG_TITLE;
import static dev.kludgeworks.eulaw.content.ElementName.PLACE_AND_DATE;
import static dev.kludgeworks.eulaw.content.ElementName.SIGNATURE;
import static dev.kludgeworks.eulaw.content.ElementName.TD;
import static dev.kludgeworks.eulaw.content.model.LegalText.attribute;
import static dev.kludgeworks.eulaw.content.model.LegalText.child;
import static dev.kludgeworks.eulaw.content.model.LegalText.content;

import dev.kludgeworks.eulaw.content.AttributeValues.OccurrenceKind;
import dev.kludgeworks.eulaw.content.ChoiceName;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.ElementName;
import dev.kludgeworks.eulaw.content.FlagName;
import dev.kludgeworks.eulaw.content.MarkAttribute;
import dev.kludgeworks.eulaw.content.Modification;
import dev.kludgeworks.eulaw.content.PublicText;
import dev.kludgeworks.eulaw.content.PublicText.Block;
import dev.kludgeworks.eulaw.content.PublicText.Cell;
import dev.kludgeworks.eulaw.content.PublicText.Edited;
import dev.kludgeworks.eulaw.content.PublicText.Figure;
import dev.kludgeworks.eulaw.content.PublicText.Footnote;
import dev.kludgeworks.eulaw.content.PublicText.Inline;
import dev.kludgeworks.eulaw.content.PublicText.KeptDeletion;
import dev.kludgeworks.eulaw.content.PublicText.Occurrence;
import dev.kludgeworks.eulaw.content.PublicText.OccurrenceWithFootnotes;
import dev.kludgeworks.eulaw.content.PublicText.Quotation;
import dev.kludgeworks.eulaw.content.PublicText.Row;
import dev.kludgeworks.eulaw.content.PublicText.Table;
import dev.kludgeworks.eulaw.content.PublicText.Tag;
import dev.kludgeworks.eulaw.content.PublicText.Text;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Turns a stored legal text, or a part of it, into the public model ({@link PublicText}).
 *
 * <p>The stored text follows the converter's schema. This class is the one place that knows both
 * forms, so a change of the schema stops here. It keeps the meaning and leaves out the form:
 *
 * <ul>
 *   <li>Occurrences, running text, tables, figures, quotations and kept deletions keep their
 *       structure.
 *   <li>Lists, groups of tables, boxes, formulas of the preamble, citations, recitals and the files
 *       of an annex give their blocks to the block around them. Their occurrences keep their kinds,
 *       for example {@code point}, {@code citation} or {@code recital}.
 *   <li>A group of rows in a table gives its heading as a heading row.
 *   <li>A displayed formula is running text, with MathML in its HTML.
 *   <li>The footnotes of the files of an annex join the footnotes of the text.
 * </ul>
 *
 * <p>Running text, in its two forms, is {@link RunningText}'s.
 */
public final class PublicTexts {
  /** The footnotes of the files of an annex, which join the footnotes of the text. */
  private final List<Footnote> footnotes = new ArrayList<>();

  private PublicTexts() {}

  /**
   * Returns the public form of a text.
   *
   * @param legalText the element of a text, {@code legalText}
   */
  public static PublicText of(Element legalText) {
    var texts = new PublicTexts();
    Inline title = null;
    List<Block> preamble = List.of();
    List<Block> body = List.of();
    List<Block> conclusions = List.of();
    List<Block> annexes = List.of();
    var footnotes = new ArrayList<Footnote>();
    for (var part : legalText.children()) {
      switch (part.name()) {
        case ElementName.PREFACE ->
            title = child(part, LONG_TITLE).map(PublicTexts::lines).orElse(null);
        case ElementName.PREAMBLE -> preamble = texts.preamble(part);
        case ElementName.BODY -> body = texts.blocks(part.children());
        case ElementName.CONCLUSIONS -> conclusions = texts.conclusions(part);
        case ElementName.ANNEXES -> annexes = texts.blocks(part.children());
        case ElementName.FOOTNOTES -> footnotes.addAll(texts.footnotes(part));
        default -> {
          // The source and the lifecycle are the version's, which the API gives elsewhere
        }
      }
    }
    footnotes.addAll(texts.footnotes);
    return new PublicText(title, preamble, body, conclusions, annexes, footnotes);
  }

  /**
   * Returns an occurrence of a text, with the footnotes that it refers to. Returns none if the text
   * has no occurrence {@code eId} outside the kept deletions of a consolidation.
   *
   * @param legalText the element of a text, {@code legalText}
   */
  public static Optional<OccurrenceWithFootnotes> occurrenceWithFootnotes(
      Element legalText, String eId) {
    return legalText.occurrences(eId, eId).stream()
        .findFirst()
        .map(occurrence -> {
          var referred = new LinkedHashSet<String>();
          references(occurrence, referred);
          var all = new LinkedHashMap<String, Footnote>();
          new PublicTexts().allFootnotes(legalText, List.of(), all);
          return new OccurrenceWithFootnotes(
              occurrence(occurrence),
              referred.stream().map(all::get).filter(Objects::nonNull).toList());
        });
  }

  /**
   * Returns an occurrence on its own, for example an occurrence of a comparison, in which {@code
   * diff:ins} and {@code diff:del} show what changed.
   */
  public static Occurrence occurrence(Element occurrence) {
    return new PublicTexts().toOccurrence(occurrence);
  }

  /**
   * Returns the wording of an occurrence of a comparison, in which {@code diff:ins} and {@code
   * diff:del} show what changed: the plain text before and after the change, and the runs of words
   * that stayed, went in and went out. The lines of the occurrence's paragraphs, and the numbers
   * and headings of the occurrences in it, end with a line feed. The occurrence's own number and
   * heading are not in it.
   */
  public static Edited edited(Element occurrence) {
    return RunningText.edited(occurrence);
  }

  // ------------------------------------------------------------------------------------- parts

  private List<Block> preamble(Element preamble) {
    var blocks = new ArrayList<Block>();
    for (var child : preamble.children()) {
      blocks.addAll(blocks(List.of(child)));
    }
    return blocks;
  }

  private List<Block> conclusions(Element conclusions) {
    var blocks = new ArrayList<Block>();
    for (var child : conclusions.children()) {
      if (child.name() == SIGNATURE) {
        for (var line : child.children()) {
          if (line.name() == PLACE_AND_DATE) {
            blocks.add(RunningText.text(line.children(), List.of()));
          } else {
            line.children().stream()
                .map(PublicTexts::lines)
                .forEach(lines -> blocks.add(new Text(lines.text(), lines.html(), List.of())));
          }
        }
      } else {
        blocks.addAll(blocks(List.of(child)));
      }
    }
    return blocks;
  }

  private List<Footnote> footnotes(Element footnotes) {
    var found = new ArrayList<Footnote>();
    for (var child : footnotes.children()) {
      if (child.name() == FOOTNOTE) {
        found.add(footnote(child, List.of()));
      } else {
        // The footnotes of the text that an amendment deleted, under the tags of the acts that
        // deleted them
        var deletedBy = tags(child);
        child.children().stream()
            .filter(footnote -> footnote.name() == FOOTNOTE)
            .forEach(footnote -> found.add(footnote(footnote, deletedBy)));
      }
    }
    return found;
  }

  private Footnote footnote(Element footnote, List<Tag> deletedBy) {
    return new Footnote(
        attribute(footnote, E_ID),
        attribute(footnote, MARKER),
        deletedBy,
        blocks(footnote.children()));
  }

  // ------------------------------------------------------------------------------------ blocks

  private List<Block> blocks(List<Element> elements) {
    var blocks = new ArrayList<Block>();
    for (var element : elements) {
      switch (element.name()) {
        case ElementName.P -> blocks.add(RunningText.text(element.children(), tags(element)));
        case ElementName.OCCURRENCE -> blocks.add(toOccurrence(element));
        case ElementName.TABLE -> blocks.add(table(element));
        case ElementName.FIGURE -> blocks.add(figure(element));
        case ElementName.QUOTED_STRUCTURE ->
            blocks.add(new Quotation(attribute(element, E_ID), blocks(element.children())));
        case ElementName.DELETED ->
            blocks.add(new KeptDeletion(tags(element), blocks(withoutTags(element))));
        case ElementName.MATH -> blocks.add(RunningText.formula(element, tags(element)));
        case ElementName.ANNOTATION -> {
          child(element, ElementName.HEADING)
              .map(PublicTexts::lines)
              .ifPresent(
                  heading -> blocks.add(new Text(heading.text(), heading.html(), List.of())));
          blocks.addAll(blocks(withoutParts(element)));
        }
        case ElementName.TABLE_GROUP -> {
          child(element, ElementName.CAPTION)
              .ifPresent(caption -> blocks.addAll(blocks(caption.children())));
          blocks.addAll(blocks(withoutParts(element)));
        }
        case ElementName.FOOTNOTES -> footnotes.addAll(footnotes(element));
        case ElementName.TAG,
            ElementName.NUM,
            ElementName.HEADING,
            ElementName.SUBHEADING,
            ElementName.CAPTION -> {
          // The block around them gives them
        }
        default ->
            // A list, a box, a formula of the preamble, citations, recitals, an introduction, the
            // file of an annex, a correction's wording: their blocks join the blocks around them
            blocks.addAll(blocks(element.children()));
      }
    }
    return blocks;
  }

  private Occurrence toOccurrence(Element occurrence) {
    return new Occurrence(
        attribute(occurrence, E_ID),
        Objects.requireNonNull(occurrence.attribute(OccurrenceKind.KIND_KEY)),
        child(occurrence, ElementName.NUM)
            .map(num -> RunningText.text(num.children()))
            .orElse(null),
        child(occurrence, ElementName.HEADING).map(PublicTexts::lines).orElse(null),
        child(occurrence, ElementName.SUBHEADING).map(PublicTexts::lines).orElse(null),
        tags(occurrence),
        blocks(content(occurrence)));
  }

  private Table table(Element table) {
    var rows = new ArrayList<Row>();
    rows(table.children(), rows);
    return new Table(
        blocksOf(table, ElementName.CAPTION),
        rows,
        child(table, ElementName.FOOTNOTES).map(this::footnotes).orElseGet(List::of),
        tags(table));
  }

  /** Adds the rows, and the rows of each group after its heading row. */
  private void rows(List<Element> elements, List<Row> rows) {
    for (var element : elements) {
      switch (element.name()) {
        case ElementName.TR ->
            rows.add(
                new Row(
                    element.is(FlagName.HEADER),
                    element.children().stream()
                        .filter(cell -> cell.name() == TD)
                        .map(this::cell)
                        .toList(),
                    element.attribute(MarkAttribute.CELL)));
        case ElementName.ROW_GROUP -> {
          var columns = Integer.parseInt(attribute(element, COLUMNS));
          var num =
              child(element, ElementName.NUM).map(n -> RunningText.text(n.children())).orElse(null);
          var heading = child(element, ElementName.HEADING).map(PublicTexts::lines).orElse(null);
          if (num != null || heading != null) {
            rows.add(headingRow(columns, title(num, heading)));
          }
          child(element, ElementName.SUBHEADING)
              .map(PublicTexts::lines)
              .ifPresent(subheading -> rows.add(headingRow(columns, subheading)));
          rows(element.children(), rows);
        }
        default -> {
          // The caption, the footnotes and the tag are the table's
        }
      }
    }
  }

  private static Row headingRow(int columns, Inline title) {
    return new Row(
        true,
        List.of(
            new Cell(
                true,
                columns > 1 ? columns : null,
                null,
                List.of(new Text(title.text(), title.html(), List.of())))));
  }

  private static Inline title(@Nullable String num, @Nullable Inline heading) {
    if (heading == null) {
      return new Inline(num == null ? "" : num, RunningText.escape(num == null ? "" : num));
    }
    if (num == null) {
      return heading;
    }
    return new Inline(num + " " + heading.text(), RunningText.escape(num) + " " + heading.html());
  }

  private Cell cell(Element cell) {
    return new Cell(
        cell.is(FlagName.HEADER),
        span(cell.attribute(COLSPAN)),
        span(cell.attribute(ROWSPAN)),
        blocks(cell.children()),
        cell.attribute(MarkAttribute.CELL));
  }

  private static @Nullable Integer span(@Nullable String span) {
    var width = span == null ? 1 : Integer.parseInt(span);
    return width == 1 ? null : width;
  }

  private Figure figure(Element figure) {
    var content = figure.written(ChoiceName.CONTENT);
    return new Figure(
        attribute(figure, SRC),
        content == null ? null : content.value(),
        blocksOf(figure, ElementName.CAPTION),
        blocksOf(figure, DESCRIPTION),
        tags(figure));
  }

  /**
   * Returns the text of a title or a heading. Its lines are inline or, where the source has them
   * so, paragraphs, directly or in {@code content}: then the lines are joined by line breaks.
   */
  private static Inline lines(Element lines) {
    var children = child(lines, CONTENT).map(Element::children).orElseGet(lines::children);
    if (children.stream().noneMatch(child -> child.name() == ElementName.P)) {
      return RunningText.inline(children);
    }
    var texts =
        new PublicTexts()
            .blocks(children).stream()
                .filter(Text.class::isInstance)
                .map(Text.class::cast)
                .toList();
    return new Inline(
        String.join("\n", texts.stream().map(Text::text).toList()),
        String.join("<br>", texts.stream().map(Text::html).toList()));
  }

  // ---------------------------------------------------------------------------------- helpers

  private static List<Tag> tags(Element element) {
    return element.children().stream()
        .filter(child -> child.name() == ElementName.TAG)
        .map(tag ->
            new Tag(
                attribute(tag, AMENDING_ACT),
                Objects.requireNonNull(tag.attribute(Modification.KEY)).word()))
        .toList();
  }

  private static List<Element> withoutTags(Element element) {
    return element.children().stream().filter(child -> child.name() != ElementName.TAG).toList();
  }

  /** Returns the blocks of an element, without its tag, heading and caption. */
  private static List<Element> withoutParts(Element element) {
    return element.children().stream()
        .filter(child ->
            child.name() != ElementName.TAG
                && child.name() != ElementName.HEADING
                && child.name() != ElementName.CAPTION)
        .toList();
  }

  /** Returns the blocks of the child {@code name} of {@code element}, or none if it has none. */
  private List<Block> blocksOf(Element element, ElementName name) {
    return child(element, name).map(part -> blocks(part.children())).orElseGet(List::of);
  }

  /** Adds the eIds of the footnotes that {@code element} refers to, in order. */
  private static void references(Element element, Set<String> eIds) {
    if (element.name() == FOOTNOTE_REF) {
      eIds.add(attribute(element, HREF).substring(1));
    }
    element.children().forEach(child -> references(child, eIds));
  }

  /**
   * Adds every footnote of the text, wherever it is, by its eId. A footnote in a {@code deleted}
   * group gets the tags of the acts that deleted it.
   */
  private void allFootnotes(Element element, List<Tag> deletedBy, Map<String, Footnote> footnotes) {
    if (element.name() == FOOTNOTE) {
      footnotes.put(attribute(element, E_ID), footnote(element, deletedBy));
      return;
    }
    var inside = element.name() == ElementName.DELETED ? tags(element) : deletedBy;
    element.children().forEach(child -> allFootnotes(child, inside, footnotes));
  }
}
