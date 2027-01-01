// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext;

import static dev.kludgeworks.eulaw.content.AttributeName.AMENDING_ACT;
import static dev.kludgeworks.eulaw.content.AttributeName.E_ID;
import static dev.kludgeworks.eulaw.content.AttributeName.HREF;
import static dev.kludgeworks.eulaw.content.AttributeName.NAME;
import static dev.kludgeworks.eulaw.content.AttributeName.V;
import static dev.kludgeworks.eulaw.content.AttributeName.XML_LANG;
import static dev.kludgeworks.eulaw.content.ElementName.ANNEXES;
import static dev.kludgeworks.eulaw.content.ElementName.ANNOTATION;
import static dev.kludgeworks.eulaw.content.ElementName.BLOCK_CONTAINER;
import static dev.kludgeworks.eulaw.content.ElementName.BODY;
import static dev.kludgeworks.eulaw.content.ElementName.CAPTION;
import static dev.kludgeworks.eulaw.content.ElementName.CHANGED;
import static dev.kludgeworks.eulaw.content.ElementName.CITATIONS;
import static dev.kludgeworks.eulaw.content.ElementName.CONCLUSIONS;
import static dev.kludgeworks.eulaw.content.ElementName.CONTENT;
import static dev.kludgeworks.eulaw.content.ElementName.DATE;
import static dev.kludgeworks.eulaw.content.ElementName.DESCRIPTION;
import static dev.kludgeworks.eulaw.content.ElementName.DOC_DATE;
import static dev.kludgeworks.eulaw.content.ElementName.DOC_NUMBER;
import static dev.kludgeworks.eulaw.content.ElementName.DOC_PURPOSE;
import static dev.kludgeworks.eulaw.content.ElementName.DOC_TYPE;
import static dev.kludgeworks.eulaw.content.ElementName.EMPHASIS;
import static dev.kludgeworks.eulaw.content.ElementName.EOL;
import static dev.kludgeworks.eulaw.content.ElementName.EVENT_REF;
import static dev.kludgeworks.eulaw.content.ElementName.FIGURE;
import static dev.kludgeworks.eulaw.content.ElementName.FILE;
import static dev.kludgeworks.eulaw.content.ElementName.FOOTNOTES;
import static dev.kludgeworks.eulaw.content.ElementName.FORMULA;
import static dev.kludgeworks.eulaw.content.ElementName.HEADING;
import static dev.kludgeworks.eulaw.content.ElementName.INTRO;
import static dev.kludgeworks.eulaw.content.ElementName.LIFECYCLE;
import static dev.kludgeworks.eulaw.content.ElementName.LONG_TITLE;
import static dev.kludgeworks.eulaw.content.ElementName.MATH;
import static dev.kludgeworks.eulaw.content.ElementName.NEW;
import static dev.kludgeworks.eulaw.content.ElementName.NUM;
import static dev.kludgeworks.eulaw.content.ElementName.OLD;
import static dev.kludgeworks.eulaw.content.ElementName.ORGANIZATION;
import static dev.kludgeworks.eulaw.content.ElementName.P;
import static dev.kludgeworks.eulaw.content.ElementName.PERSON;
import static dev.kludgeworks.eulaw.content.ElementName.PLACE_AND_DATE;
import static dev.kludgeworks.eulaw.content.ElementName.PREAMBLE;
import static dev.kludgeworks.eulaw.content.ElementName.PREFACE;
import static dev.kludgeworks.eulaw.content.ElementName.PUBLICATION;
import static dev.kludgeworks.eulaw.content.ElementName.QUOTED_STRUCTURE;
import static dev.kludgeworks.eulaw.content.ElementName.RECITALS;
import static dev.kludgeworks.eulaw.content.ElementName.REF;
import static dev.kludgeworks.eulaw.content.ElementName.ROLE;
import static dev.kludgeworks.eulaw.content.ElementName.SIGNATORY;
import static dev.kludgeworks.eulaw.content.ElementName.SIGNATURE;
import static dev.kludgeworks.eulaw.content.ElementName.SOURCE;
import static dev.kludgeworks.eulaw.content.ElementName.SPAN;
import static dev.kludgeworks.eulaw.content.ElementName.SUBHEADING;
import static dev.kludgeworks.eulaw.content.ElementName.T;
import static dev.kludgeworks.eulaw.content.ElementName.TABLE;
import static dev.kludgeworks.eulaw.content.ElementName.TABLE_GROUP;
import static dev.kludgeworks.eulaw.content.ElementName.TAG;
import static dev.kludgeworks.eulaw.content.ElementName.TR;

import dev.kludgeworks.eulaw.content.AttributeKey;
import dev.kludgeworks.eulaw.content.AttributeName;
import dev.kludgeworks.eulaw.content.ChoiceName;
import dev.kludgeworks.eulaw.content.FlagName;
import dev.kludgeworks.eulaw.content.ForeignAttribute;
import dev.kludgeworks.eulaw.content.Mark;
import dev.kludgeworks.eulaw.content.MarkAttribute;
import dev.kludgeworks.eulaw.content.MathName;
import dev.kludgeworks.eulaw.content.Name;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The elements of legal-text that have no logic: a row says what each of them is in HTML. Most are
 * a tag with a class around what is in the element. Composables handle the other elements.
 *
 * <p>The key of a row is the {@link Place} of its element: its name and, for a row for an element
 * in one parent only, the name of that parent. For example, a caption in a figure.
 *
 * <p>{@code RowElement.kt} renders each row with Compose HTML.
 */
@NullMarked
// The repeated literals are the HTML names div, span and class. Each row reads as the HTML that it
// writes, and a constant for a name would hide that.
@SuppressWarnings("PMD.AvoidDuplicateLiterals")
final class Rows {

  /** The name of an element, in the parent {@code parent}, or in any parent if that is null. */
  @ValueObject
  record Place(@Nullable Name parent, Name name) {}

  /** What a row writes for an element. */
  sealed interface Row {}

  /** A tag, its attributes in order, and what is between its start and its end. */
  record Tag(String name, List<Attribute> attributes, Body body) implements Row {}

  /** A tag with no end and nothing in it, for example {@code <br>}. */
  @SuppressWarnings(
      "AvoidCommonTypeNames") // the element is HTML's "void element"; Kotlin reads this name
  record Void(String name) implements Row {}

  /** Nothing: the page does not show the element. */
  record Hidden() implements Row {}

  /** The value of an attribute of the element, as text. */
  record Value(AttributeKey from) implements Row {}

  /** What is between the start and the end of a tag. */
  enum Body {
    /** The children of the element, each as it renders. */
    CHILDREN,
    /** The text of the element. */
    TEXT,
    /** Nothing. */
    NOTHING
  }

  /** An attribute of a tag. */
  sealed interface Attribute {
    String name();
  }

  /** An attribute with the same value for each element. */
  record Fixed(String name, String value) implements Attribute {}

  /**
   * An attribute with the value of the attribute {@code from} of the element. The tag does not have
   * it if the element does not.
   */
  record Copied(String name, AttributeKey from) implements Attribute {}

  /** An attribute whose value is {@code start}, then the attribute {@code from} of the element. */
  record Ending(String name, String start, AttributeKey from) implements Attribute {}

  private static final Map<Place, Row> BY_PLACE = rows();

  private Rows() {}

  /** Returns the row for an element at {@code place}, or null if it has none. */
  static @Nullable Row of(Place place) {
    return BY_PLACE.get(place);
  }

  private static Map<Place, Row> rows() {
    var rows = new HashMap<Place, Row>();
    structure(rows);
    blocks(rows);
    tablesAndFigures(rows);
    runningText(rows);
    signatures(rows);
    formulas(rows);
    return Map.copyOf(rows);
  }

  private static void structure(Map<Place, Row> rows) {
    // the structure of a text
    rows.put(at(ANNEXES), block("div", "annexes"));
    rows.put(at(BODY), block("div", "body"));
    rows.put(at(CITATIONS), block("div", "citations"));
    rows.put(at(CONTENT), block("div", "content"));
    rows.put(at(FILE), block("div", "file"));
    rows.put(at(INTRO), block("div", "intro"));
    rows.put(at(RECITALS), block("div", "recitals"));
    rows.put(at(CONCLUSIONS), block("div", "conclusions final"));
    rows.put(at(PREFACE), block("header", "preface"));
    rows.put(
        at(PREAMBLE),
        tag("section", Body.CHILDREN, new Fixed("class", "preamble"), new Copied("id", E_ID)));
    rows.put(at(LONG_TITLE), block("h1", "long-title"));
    rows.put(in(LONG_TITLE, P), block("span", "norm"));
    rows.put(at(DOC_DATE), time("doc-date"));
    rows.put(at(DOC_NUMBER), block("span", "doc-number"));
    rows.put(at(DOC_PURPOSE), block("span", "doc-purpose"));
    rows.put(at(DOC_TYPE), block("span", "doc-type"));
    // what the page does not show
    for (var name : List.of(EVENT_REF, LIFECYCLE, PUBLICATION, SOURCE)) {
      rows.put(at(name), new Hidden());
    }
    // a tag in a table or in a row of a table has no place there: the row shows it
    rows.put(in(TABLE, TAG), new Hidden());
    rows.put(in(TR, TAG), new Hidden());
  }

  private static void blocks(Map<Place, Row> rows) {
    // blocks
    rows.put(at(P), block("p", "norm"));
    rows.put(at(NUM), block("span", "num"));
    rows.put(at(HEADING), block("span", "heading"));
    rows.put(at(SUBHEADING), block("span", "subheading"));
    rows.put(
        at(BLOCK_CONTAINER),
        tag(
            "div",
            Body.CHILDREN,
            new Ending("class", "block-container emphasis-", ChoiceName.EMPHASIS),
            new Copied("lang", XML_LANG)));
    rows.put(
        at(QUOTED_STRUCTURE),
        tag(
            "blockquote",
            Body.CHILDREN,
            new Fixed("class", "quoted-structure"),
            new Copied("id", E_ID)));
    rows.put(at(ANNOTATION), block("aside", "annotation"));
    rows.put(at(FOOTNOTES), block("aside", "footnotes"));
    rows.put(at(FORMULA), tag("div", Body.CHILDREN, new Ending("class", "formula formula-", NAME)));
    rows.put(at(NEW), block("div", "correction-new"));
    rows.put(at(OLD), block("div", "correction-old"));
  }

  private static void tablesAndFigures(Map<Place, Row> rows) {
    // tables and figures
    rows.put(at(TABLE_GROUP), block("div", "table-group"));
    rows.put(in(TABLE, CAPTION), tag("caption", Body.CHILDREN));
    rows.put(in(TABLE, FOOTNOTES), block("aside", "footnotes table-footnotes"));
    rows.put(
        at(TR),
        tag(
            "tr",
            Body.CHILDREN,
            new Copied("data-header", FlagName.HEADER),
            new Copied("data-cell", MarkAttribute.CELL)));
    rows.put(in(FIGURE, CAPTION), tag("figcaption", Body.CHILDREN));
    rows.put(at(CAPTION), block("div", "caption"));
    rows.put(at(DESCRIPTION), block("div", "description"));
  }

  private static void runningText(Map<Place, Row> rows) {
    // running text
    rows.put(at(T), new Value(V));
    rows.put(at(EOL), new Void("br"));
    rows.put(
        at(EMPHASIS),
        tag("span", Body.CHILDREN, new Ending("class", "emphasis-", ChoiceName.KIND)));
    rows.put(at(SPAN), tag("span", Body.CHILDREN, new Copied("lang", XML_LANG)));
    rows.put(at(DATE), tag("time", Body.CHILDREN, new Copied("datetime", AttributeName.DATE)));
    rows.put(
        at(REF),
        tag(
            "a",
            Body.CHILDREN,
            new Ending("class", "ref ref-", ChoiceName.KIND),
            new Copied("href", HREF)));
    rows.put(
        at(CHANGED),
        tag(
            "ins",
            Body.CHILDREN,
            new Fixed("class", "changed"),
            new Copied("data-act", AMENDING_ACT),
            new Copied("data-modification", ChoiceName.MODIFICATION)));
    // the edits of a comparison
    rows.put(at(Mark.INS), block("ins", "diff"));
  }

  private static void signatures(Map<Place, Row> rows) {
    // signatures
    rows.put(at(SIGNATURE), block("div", "signature"));
    rows.put(at(SIGNATORY), block("div", "signatory"));
    rows.put(at(PLACE_AND_DATE), block("p", "place-and-date"));
    rows.put(at(ORGANIZATION), block("div", "signatory-organization"));
    rows.put(at(PERSON), block("div", "signatory-person"));
    rows.put(at(ROLE), block("div", "signatory-role"));
  }

  private static void formulas(Map<Place, Row> rows) {
    // formulas: MathML, as the browser reads it
    rows.put(at(MATH), block("span", "math"));
    math(rows, MathName.MATH, Body.CHILDREN, ForeignAttribute.DISPLAY);
    for (var name :
        List.of(
            MathName.MFRAC,
            MathName.MROOT,
            MathName.MROW,
            MathName.MSQRT,
            MathName.MSUB,
            MathName.MSUBSUP,
            MathName.MSUP)) {
      math(rows, name, Body.CHILDREN);
    }
    for (var name : List.of(MathName.MOVER, MathName.MUNDER, MathName.MUNDEROVER)) {
      math(rows, name, Body.CHILDREN, ForeignAttribute.ACCENT);
    }
    math(rows, MathName.MI, Body.TEXT, ForeignAttribute.MATHVARIANT);
    math(rows, MathName.MN, Body.TEXT);
    math(rows, MathName.MTEXT, Body.TEXT);
    math(
        rows,
        MathName.MO,
        Body.TEXT,
        ForeignAttribute.FENCE,
        ForeignAttribute.LARGEOP,
        ForeignAttribute.ACCENT);
  }

  /** Adds an element of MathML. HTML has the same names for it and for its attributes. */
  private static void math(
      Map<Place, Row> rows, MathName name, Body body, ForeignAttribute... copied) {
    var attributes =
        Arrays.stream(copied).<Attribute>map(each -> new Copied(each.value(), each)).toList();
    rows.put(at(name), new Tag(name.local(), attributes, body));
  }

  private static Place at(Name name) {
    return new Place(null, name);
  }

  private static Place in(Name parent, Name name) {
    return new Place(parent, name);
  }

  private static Row block(String tag, String classes) {
    return tag(tag, Body.CHILDREN, new Fixed("class", classes));
  }

  private static Row tag(String name, Body body, Attribute... attributes) {
    return new Tag(name, List.of(attributes), body);
  }

  private static Row time(String classes) {
    return tag(
        "time",
        Body.CHILDREN,
        new Fixed("class", classes),
        new Copied("datetime", AttributeName.DATE));
  }
}
