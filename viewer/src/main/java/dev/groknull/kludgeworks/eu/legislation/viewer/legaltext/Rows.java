// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import gg.jte.html.HtmlTemplateOutput;
import gg.jte.runtime.TemplateUtils;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The elements of legal-text that have no logic: a row says what each of them is in HTML. Most are
 * a tag with a class around what is in the element. An element with logic has a template in {@code
 * legaltext/}, not a row.
 *
 * <p>The key of a row is the name of its element as a path ({@link LegalRenderer#path}). A row for
 * an element in one parent only has the path of the parent first. For example, {@code
 * figure/caption} is the caption of a figure.
 *
 * <p>A row writes as a template does: jte escapes each value of the element.
 */
final class Rows {

  /** What a row writes for an element. */
  sealed interface Row {}

  /** A tag, its attributes in order, and what is between its start and its end. */
  record Tag(String name, List<Attribute> attributes, Body body) implements Row {}

  /** Markup that is the same for each element, for example {@code <br>}. It can be empty. */
  record Markup(String html) implements Row {}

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

  private static final Map<String, Row> ROWS = rows();

  private Rows() {}

  /** Returns the row for the element at {@code path}, or null if it has none. */
  static @Nullable Row of(String path) {
    return ROWS.get(path);
  }

  /** Writes {@code element} as {@code row} says. */
  static void write(Row row, Element element, LegalRenderer html, HtmlTemplateOutput out) {
    switch (row) {
      case Markup markup -> out.writeContent(markup.html());
      case Value value -> {
        out.setContext("html", null);
        out.writeUserContent(element.attribute(value.from()));
      }
      case Tag tag -> {
        out.writeContent("<" + tag.name());
        tag.attributes().forEach(attribute -> write(attribute, tag.name(), element, out));
        out.writeContent(">");
        out.setContext(tag.name(), null);
        switch (tag.body()) {
          case CHILDREN -> html.children(element).writeTo(out);
          case TEXT -> out.writeUserContent(element.text());
          case NOTHING -> {}
        }
        out.writeContent("</" + tag.name() + ">");
      }
    }
  }

  private static void write(
      Attribute attribute, String tag, Element element, HtmlTemplateOutput out) {
    switch (attribute) {
      case Fixed fixed -> out.writeContent(" " + fixed.name() + "=\"" + fixed.value() + "\"");
      case Copied copied -> {
        var value = element.attribute(copied.from());
        if (TemplateUtils.isAttributeRendered(value)) {
          value(" " + copied.name() + "=\"", tag, copied.name(), value, out);
        }
      }
      case Ending ending ->
          value(
              " " + ending.name() + "=\"" + ending.start(),
              tag,
              ending.name(),
              element.attribute(ending.from()),
              out);
    }
  }

  private static void value(
      String start, String tag, String name, @Nullable String value, HtmlTemplateOutput out) {
    out.writeContent(start);
    out.setContext(tag, name);
    out.writeUserContent(value);
    out.setContext(tag, null);
    out.writeContent("\"");
  }

  private static Map<String, Row> rows() {
    var rows = new HashMap<String, Row>();
    // the structure of a text
    for (var name :
        List.of("annexes", "body", "citations", "content", "file", "intro", "recitals")) {
      rows.put(name, block("div", name));
    }
    rows.put("conclusions", block("div", "conclusions final"));
    rows.put("preface", block("header", "preface"));
    rows.put(
        "preamble",
        tag("section", Body.CHILDREN, new Fixed("class", "preamble"), new Copied("id", "eId")));
    rows.put("longTitle", block("h1", "long-title"));
    rows.put("longTitle/p", block("span", "norm"));
    rows.put("docDate", time("doc-date"));
    rows.put("docNumber", block("span", "doc-number"));
    rows.put("docPurpose", block("span", "doc-purpose"));
    rows.put("docType", block("span", "doc-type"));
    // what the page does not show
    for (var name : List.of("eventRef", "lifecycle", "publication", "source")) {
      rows.put(name, new Markup(""));
    }
    // a tag in a table or in a row of a table has no place there: the row shows it
    rows.put("table/tag", new Markup(""));
    rows.put("tr/tag", new Markup(""));
    // blocks
    rows.put("p", block("p", "norm"));
    rows.put("num", block("span", "num"));
    rows.put("heading", block("span", "heading"));
    rows.put("subheading", block("span", "subheading"));
    rows.put(
        "blockContainer",
        tag(
            "div",
            Body.CHILDREN,
            new Ending("class", "block-container emphasis-", "emphasis"),
            new Copied("lang", "xml:lang")));
    rows.put(
        "quotedStructure",
        tag(
            "blockquote",
            Body.CHILDREN,
            new Fixed("class", "quoted-structure"),
            new Copied("id", "eId")));
    rows.put("annotation", block("aside", "annotation"));
    rows.put("footnotes", block("aside", "footnotes"));
    rows.put("formula", tag("div", Body.CHILDREN, new Ending("class", "formula formula-", "name")));
    rows.put("new", block("div", "correction-new"));
    rows.put("old", block("div", "correction-old"));
    // tables and figures
    rows.put("tableGroup", block("div", "table-group"));
    rows.put("table/caption", tag("caption", Body.CHILDREN));
    rows.put("table/footnotes", block("aside", "footnotes table-footnotes"));
    rows.put(
        "tr",
        tag(
            "tr",
            Body.CHILDREN,
            new Copied("data-header", "header"),
            new Copied("data-cell", "cell")));
    rows.put("figure/caption", tag("figcaption", Body.CHILDREN));
    rows.put("caption", block("div", "caption"));
    rows.put("description", block("div", "description"));
    // running text
    rows.put("t", new Value("v"));
    rows.put("eol", new Markup("<br>"));
    rows.put("emphasis", tag("span", Body.CHILDREN, new Ending("class", "emphasis-", "kind")));
    rows.put("span", tag("span", Body.CHILDREN, new Copied("lang", "xml:lang")));
    rows.put("date", tag("time", Body.CHILDREN, new Copied("datetime", "date")));
    rows.put(
        "ref",
        tag(
            "a",
            Body.CHILDREN,
            new Ending("class", "ref ref-", "kind"),
            new Copied("href", "href")));
    rows.put(
        "changed",
        tag(
            "ins",
            Body.CHILDREN,
            new Fixed("class", "changed"),
            new Copied("data-act", "amendingAct"),
            new Copied("data-modification", "modification")));
    // the edits of a comparison
    rows.put("diff/ins", block("ins", "diff"));
    // signatures
    rows.put("signature", block("div", "signature"));
    rows.put("signatory", block("div", "signatory"));
    rows.put("placeAndDate", block("p", "place-and-date"));
    rows.put("organization", block("div", "signatory-organization"));
    rows.put("person", block("div", "signatory-person"));
    rows.put("role", block("div", "signatory-role"));
    // formulas: MathML, as the browser reads it
    rows.put("math", block("span", "math"));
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
    return Map.copyOf(rows);
  }

  private static Row block(String tag, String classes) {
    return tag(tag, Body.CHILDREN, new Fixed("class", classes));
  }

  private static Row tag(String name, Body body, Attribute... attributes) {
    return new Tag(name, List.of(attributes), body);
  }

  private static Row time(String classes) {
    return tag("time", Body.CHILDREN, new Fixed("class", classes), new Copied("datetime", "date"));
  }
}
