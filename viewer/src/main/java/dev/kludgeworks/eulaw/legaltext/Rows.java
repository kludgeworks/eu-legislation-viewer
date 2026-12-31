// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext;

import static dev.kludgeworks.eulaw.content.AttributeNames.AMENDING_ACT;
import static dev.kludgeworks.eulaw.content.AttributeNames.E_ID;
import static dev.kludgeworks.eulaw.content.AttributeNames.HEADER;
import static dev.kludgeworks.eulaw.content.AttributeNames.HREF;
import static dev.kludgeworks.eulaw.content.AttributeNames.KIND;
import static dev.kludgeworks.eulaw.content.AttributeNames.MODIFICATION;
import static dev.kludgeworks.eulaw.content.AttributeNames.NAME;
import static dev.kludgeworks.eulaw.content.AttributeNames.V;
import static dev.kludgeworks.eulaw.content.AttributeNames.XML_LANG;
import static dev.kludgeworks.eulaw.content.ElementNames.ANNEXES;
import static dev.kludgeworks.eulaw.content.ElementNames.ANNOTATION;
import static dev.kludgeworks.eulaw.content.ElementNames.BLOCK_CONTAINER;
import static dev.kludgeworks.eulaw.content.ElementNames.BODY;
import static dev.kludgeworks.eulaw.content.ElementNames.CAPTION;
import static dev.kludgeworks.eulaw.content.ElementNames.CHANGED;
import static dev.kludgeworks.eulaw.content.ElementNames.CITATIONS;
import static dev.kludgeworks.eulaw.content.ElementNames.CONCLUSIONS;
import static dev.kludgeworks.eulaw.content.ElementNames.CONTENT;
import static dev.kludgeworks.eulaw.content.ElementNames.DATE;
import static dev.kludgeworks.eulaw.content.ElementNames.DESCRIPTION;
import static dev.kludgeworks.eulaw.content.ElementNames.DOC_DATE;
import static dev.kludgeworks.eulaw.content.ElementNames.DOC_NUMBER;
import static dev.kludgeworks.eulaw.content.ElementNames.DOC_PURPOSE;
import static dev.kludgeworks.eulaw.content.ElementNames.DOC_TYPE;
import static dev.kludgeworks.eulaw.content.ElementNames.EMPHASIS;
import static dev.kludgeworks.eulaw.content.ElementNames.EOL;
import static dev.kludgeworks.eulaw.content.ElementNames.EVENT_REF;
import static dev.kludgeworks.eulaw.content.ElementNames.FIGURE;
import static dev.kludgeworks.eulaw.content.ElementNames.FILE;
import static dev.kludgeworks.eulaw.content.ElementNames.FOOTNOTES;
import static dev.kludgeworks.eulaw.content.ElementNames.FORMULA;
import static dev.kludgeworks.eulaw.content.ElementNames.HEADING;
import static dev.kludgeworks.eulaw.content.ElementNames.INTRO;
import static dev.kludgeworks.eulaw.content.ElementNames.LIFECYCLE;
import static dev.kludgeworks.eulaw.content.ElementNames.LONG_TITLE;
import static dev.kludgeworks.eulaw.content.ElementNames.MATH;
import static dev.kludgeworks.eulaw.content.ElementNames.NEW;
import static dev.kludgeworks.eulaw.content.ElementNames.NUM;
import static dev.kludgeworks.eulaw.content.ElementNames.OLD;
import static dev.kludgeworks.eulaw.content.ElementNames.ORGANIZATION;
import static dev.kludgeworks.eulaw.content.ElementNames.P;
import static dev.kludgeworks.eulaw.content.ElementNames.PERSON;
import static dev.kludgeworks.eulaw.content.ElementNames.PLACE_AND_DATE;
import static dev.kludgeworks.eulaw.content.ElementNames.PREAMBLE;
import static dev.kludgeworks.eulaw.content.ElementNames.PREFACE;
import static dev.kludgeworks.eulaw.content.ElementNames.PUBLICATION;
import static dev.kludgeworks.eulaw.content.ElementNames.QUOTED_STRUCTURE;
import static dev.kludgeworks.eulaw.content.ElementNames.RECITALS;
import static dev.kludgeworks.eulaw.content.ElementNames.REF;
import static dev.kludgeworks.eulaw.content.ElementNames.ROLE;
import static dev.kludgeworks.eulaw.content.ElementNames.SIGNATORY;
import static dev.kludgeworks.eulaw.content.ElementNames.SIGNATURE;
import static dev.kludgeworks.eulaw.content.ElementNames.SOURCE;
import static dev.kludgeworks.eulaw.content.ElementNames.SPAN;
import static dev.kludgeworks.eulaw.content.ElementNames.SUBHEADING;
import static dev.kludgeworks.eulaw.content.ElementNames.T;
import static dev.kludgeworks.eulaw.content.ElementNames.TABLE;
import static dev.kludgeworks.eulaw.content.ElementNames.TABLE_GROUP;
import static dev.kludgeworks.eulaw.content.ElementNames.TAG;
import static dev.kludgeworks.eulaw.content.ElementNames.TR;

import dev.kludgeworks.eulaw.content.AttributeNames;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The elements of legal-text that have no logic: a row says what each of them is in HTML. Most are
 * a tag with a class around what is in the element. Composables handle the other elements.
 *
 * <p>The key of a row is the name of its element as a path. A prefix is a folder, so {@code m:mi}
 * is {@code m/mi}. A row for an element in one parent only has the path of the parent first. For
 * example, {@code figure/caption} is the caption of a figure.
 *
 * <p>{@code RowElement.kt} renders each row with Compose HTML.
 */
@NullMarked
// The repeated literals are the HTML names div, span and class. Each row reads as the HTML that it
// writes, and a constant for a name would hide that.
@SuppressWarnings("PMD.AvoidDuplicateLiterals")
final class Rows {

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
  record Value(String from) implements Row {}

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
  record Copied(String name, String from) implements Attribute {}

  /** An attribute whose value is {@code start}, then the attribute {@code from} of the element. */
  record Ending(String name, String start, String from) implements Attribute {}

  private static final Map<String, Row> BY_PATH = rows();

  private Rows() {}

  /** Returns the row for the element at {@code path}, or null if it has none. */
  static @Nullable Row of(String path) {
    return BY_PATH.get(path);
  }

  private static Map<String, Row> rows() {
    var rows = new HashMap<String, Row>();
    structure(rows);
    blocks(rows);
    tablesAndFigures(rows);
    runningText(rows);
    signatures(rows);
    formulas(rows);
    return Map.copyOf(rows);
  }

  private static void structure(Map<String, Row> rows) {
    // the structure of a text
    for (var name : List.of(ANNEXES, BODY, CITATIONS, CONTENT, FILE, INTRO, RECITALS)) {
      rows.put(name, block("div", name));
    }
    rows.put(CONCLUSIONS, block("div", "conclusions final"));
    rows.put(PREFACE, block("header", "preface"));
    rows.put(
        PREAMBLE,
        tag("section", Body.CHILDREN, new Fixed("class", "preamble"), new Copied("id", E_ID)));
    rows.put(LONG_TITLE, block("h1", "long-title"));
    rows.put(in(LONG_TITLE, P), block("span", "norm"));
    rows.put(DOC_DATE, time("doc-date"));
    rows.put(DOC_NUMBER, block("span", "doc-number"));
    rows.put(DOC_PURPOSE, block("span", "doc-purpose"));
    rows.put(DOC_TYPE, block("span", "doc-type"));
    // what the page does not show
    for (var name : List.of(EVENT_REF, LIFECYCLE, PUBLICATION, SOURCE)) {
      rows.put(name, new Hidden());
    }
    // a tag in a table or in a row of a table has no place there: the row shows it
    rows.put(in(TABLE, TAG), new Hidden());
    rows.put(in(TR, TAG), new Hidden());
  }

  private static void blocks(Map<String, Row> rows) {
    // blocks
    rows.put(P, block("p", "norm"));
    rows.put(NUM, block("span", "num"));
    rows.put(HEADING, block("span", "heading"));
    rows.put(SUBHEADING, block("span", "subheading"));
    rows.put(
        BLOCK_CONTAINER,
        tag(
            "div",
            Body.CHILDREN,
            new Ending("class", "block-container emphasis-", AttributeNames.EMPHASIS),
            new Copied("lang", XML_LANG)));
    rows.put(
        QUOTED_STRUCTURE,
        tag(
            "blockquote",
            Body.CHILDREN,
            new Fixed("class", "quoted-structure"),
            new Copied("id", E_ID)));
    rows.put(ANNOTATION, block("aside", "annotation"));
    rows.put(FOOTNOTES, block("aside", "footnotes"));
    rows.put(FORMULA, tag("div", Body.CHILDREN, new Ending("class", "formula formula-", NAME)));
    rows.put(NEW, block("div", "correction-new"));
    rows.put(OLD, block("div", "correction-old"));
  }

  private static void tablesAndFigures(Map<String, Row> rows) {
    // tables and figures
    rows.put(TABLE_GROUP, block("div", "table-group"));
    rows.put(in(TABLE, CAPTION), tag("caption", Body.CHILDREN));
    rows.put(in(TABLE, FOOTNOTES), block("aside", "footnotes table-footnotes"));
    rows.put(
        TR,
        tag(
            "tr",
            Body.CHILDREN,
            new Copied("data-header", HEADER),
            new Copied("data-cell", "cell")));
    rows.put(in(FIGURE, CAPTION), tag("figcaption", Body.CHILDREN));
    rows.put(CAPTION, block("div", "caption"));
    rows.put(DESCRIPTION, block("div", "description"));
  }

  private static void runningText(Map<String, Row> rows) {
    // running text
    rows.put(T, new Value(V));
    rows.put(EOL, new Void("br"));
    rows.put(EMPHASIS, tag("span", Body.CHILDREN, new Ending("class", "emphasis-", KIND)));
    rows.put(SPAN, tag("span", Body.CHILDREN, new Copied("lang", XML_LANG)));
    rows.put(DATE, tag("time", Body.CHILDREN, new Copied("datetime", AttributeNames.DATE)));
    rows.put(
        REF,
        tag("a", Body.CHILDREN, new Ending("class", "ref ref-", KIND), new Copied("href", HREF)));
    rows.put(
        CHANGED,
        tag(
            "ins",
            Body.CHILDREN,
            new Fixed("class", "changed"),
            new Copied("data-act", AMENDING_ACT),
            new Copied("data-modification", MODIFICATION)));
    // the edits of a comparison
    rows.put("diff/ins", block("ins", "diff"));
  }

  private static void signatures(Map<String, Row> rows) {
    // signatures
    rows.put(SIGNATURE, block("div", "signature"));
    rows.put(SIGNATORY, block("div", "signatory"));
    rows.put(PLACE_AND_DATE, block("p", "place-and-date"));
    rows.put(ORGANIZATION, block("div", "signatory-organization"));
    rows.put(PERSON, block("div", "signatory-person"));
    rows.put(ROLE, block("div", "signatory-role"));
  }

  private static void formulas(Map<String, Row> rows) {
    // formulas: MathML, as the browser reads it
    rows.put(MATH, block("span", "math"));
    rows.put("m/math", tag("math", Body.CHILDREN, new Copied("display", "display")));
    for (var name : List.of("mfrac", "mroot", "mrow", "msqrt", "msub", "msubsup", "msup")) {
      rows.put("m/" + name, tag(name, Body.CHILDREN));
    }
    for (var name : List.of("mover", "munder", "munderover")) {
      rows.put("m/" + name, tag(name, Body.CHILDREN, new Copied("accent", "accent")));
    }
    rows.put("m/mi", tag("mi", Body.TEXT, new Copied("mathvariant", "mathvariant")));
    rows.put("m/mn", tag("mn", Body.TEXT));
    rows.put("m/mtext", tag("mtext", Body.TEXT));
    rows.put(
        "m/mo",
        tag(
            "mo",
            Body.TEXT,
            new Copied("fence", "fence"),
            new Copied("largeop", "largeop"),
            new Copied("accent", "accent")));
  }

  /** Returns the path of the element {@code child} in the element {@code parent}. */
  private static String in(String parent, String child) {
    return parent + "/" + child;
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
        new Copied("datetime", AttributeNames.DATE));
  }
}
