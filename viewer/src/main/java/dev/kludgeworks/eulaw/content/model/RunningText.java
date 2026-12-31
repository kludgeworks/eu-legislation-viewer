// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content.model;

import static dev.kludgeworks.eulaw.content.AttributeNames.AMENDING_ACT;
import static dev.kludgeworks.eulaw.content.AttributeNames.END_QUOTE;
import static dev.kludgeworks.eulaw.content.AttributeNames.HREF;
import static dev.kludgeworks.eulaw.content.AttributeNames.KIND;
import static dev.kludgeworks.eulaw.content.AttributeNames.MARKER;
import static dev.kludgeworks.eulaw.content.AttributeNames.MODIFICATION;
import static dev.kludgeworks.eulaw.content.AttributeNames.SRC;
import static dev.kludgeworks.eulaw.content.AttributeNames.START_QUOTE;
import static dev.kludgeworks.eulaw.content.AttributeNames.V;
import static dev.kludgeworks.eulaw.content.AttributeNames.XML_LANG;
import static dev.kludgeworks.eulaw.content.ElementNames.CAPTION;
import static dev.kludgeworks.eulaw.content.ElementNames.CHANGED;
import static dev.kludgeworks.eulaw.content.ElementNames.DATE;
import static dev.kludgeworks.eulaw.content.ElementNames.DELETED;
import static dev.kludgeworks.eulaw.content.ElementNames.DOC_DATE;
import static dev.kludgeworks.eulaw.content.ElementNames.EMPHASIS;
import static dev.kludgeworks.eulaw.content.ElementNames.EOL;
import static dev.kludgeworks.eulaw.content.ElementNames.FOOTNOTES;
import static dev.kludgeworks.eulaw.content.ElementNames.FOOTNOTE_REF;
import static dev.kludgeworks.eulaw.content.ElementNames.HEADING;
import static dev.kludgeworks.eulaw.content.ElementNames.IMG;
import static dev.kludgeworks.eulaw.content.ElementNames.MATH;
import static dev.kludgeworks.eulaw.content.ElementNames.NUM;
import static dev.kludgeworks.eulaw.content.ElementNames.NUMBER;
import static dev.kludgeworks.eulaw.content.ElementNames.OCCURRENCE;
import static dev.kludgeworks.eulaw.content.ElementNames.P;
import static dev.kludgeworks.eulaw.content.ElementNames.QUOTE;
import static dev.kludgeworks.eulaw.content.ElementNames.REF;
import static dev.kludgeworks.eulaw.content.ElementNames.SPAN;
import static dev.kludgeworks.eulaw.content.ElementNames.SUBHEADING;
import static dev.kludgeworks.eulaw.content.ElementNames.T;
import static dev.kludgeworks.eulaw.content.ElementNames.TAG;
import static dev.kludgeworks.eulaw.content.model.LegalText.attribute;
import static dev.kludgeworks.eulaw.content.model.LegalText.child;
import static dev.kludgeworks.eulaw.content.model.LegalText.content;

import dev.kludgeworks.eulaw.content.AttributeNames;
import dev.kludgeworks.eulaw.content.AttributeValues.EmphasisKind;
import dev.kludgeworks.eulaw.content.AttributeValues.RefKind;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.PublicText.Edited;
import dev.kludgeworks.eulaw.content.PublicText.Inline;
import dev.kludgeworks.eulaw.content.PublicText.Run;
import dev.kludgeworks.eulaw.content.PublicText.Run.Op;
import dev.kludgeworks.eulaw.content.PublicText.Tag;
import dev.kludgeworks.eulaw.content.PublicText.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Makes the running text of the public model from the inline elements of a stored text: its plain
 * text, its HTML, and the runs of words of an occurrence of a comparison.
 *
 * <p>The plain text is the text as printed, without the markers of footnotes and without the words
 * that an amendment deleted. The HTML uses only these elements:
 *
 * <ul>
 *   <li>{@code b}, {@code i}, {@code u}, {@code s}, {@code sup} and {@code sub} for typefaces, and
 *       {@code span} with the class {@code uc}, {@code sc}, {@code expanded} or {@code box} for the
 *       others;
 *   <li>{@code time}, with {@code datetime}, for a date;
 *   <li>{@code cite} for a reference to the Official Journal, and {@code a} for a link;
 *   <li>{@code sup} with {@code a}, whose {@code href} is {@code #} and a footnote's eId, for the
 *       marker of a footnote;
 *   <li>{@code br} for a line break, {@code span} with {@code lang} for another language, and
 *       {@code img} with {@code data-file} for an image;
 *   <li>{@code span} with {@code data-act} and {@code data-modification} for words that an amending
 *       act changed, and {@code s} with the same attributes for words that it deleted;
 *   <li>{@code ins} and {@code del} for the edits of a comparison;
 *   <li>{@code math}, in MathML, for a formula.
 * </ul>
 */
final class RunningText {
  private static final String MATHML = "http://www.w3.org/1998/Math/MathML";

  /** The typefaces that have an element of their own in HTML. */
  private static final Map<String, String> TYPEFACES =
      Map.of(
          EmphasisKind.B, "b",
          EmphasisKind.I, "i",
          EmphasisKind.U, "u",
          EmphasisKind.SUP, "sup",
          EmphasisKind.SUB, "sub",
          EmphasisKind.STRIKE, "s");

  private RunningText() {}

  /**
   * Returns the wording of an occurrence of a comparison, in which {@code diff:ins} and {@code
   * diff:del} show what changed. See {@link PublicTexts#edited}.
   */
  static Edited edited(Element occurrence) {
    var words = new Words();
    lines(content(occurrence), words);
    return new Edited(words.before().strip(), words.after().strip(), words.runs());
  }

  /** Returns inline elements as running text, in its two forms. */
  static Inline inline(List<Element> inline) {
    var html = new StringBuilder();
    html(inline, html);
    return new Inline(text(inline), html.toString());
  }

  /** Returns a displayed formula as running text, with MathML in its HTML. */
  static Text formula(Element math, List<Tag> tags) {
    var text = new StringBuilder();
    var html = new StringBuilder();
    for (var child : math.children()) {
      if (Element.PREFIXED_MATH.equals(child.name())) {
        mathText(child, text);
        mathml(child, html, true);
      }
    }
    return new Text(text.toString(), html.toString(), tags);
  }

  /** Returns a paragraph of running text, with {@code tags}. */
  static Text text(List<Element> inline, List<Tag> tags) {
    var text = text(inline);
    var html = new StringBuilder();
    html(inline, html);
    return new Text(text, html.toString(), tags);
  }

  /** Returns the plain text: what is printed and in force. */
  static String text(List<Element> inline) {
    var words = new Words();
    words(inline, Op.EQUAL, words);
    return words.after();
  }

  /**
   * Adds the words of running text to {@code words} as {@code op} did them, or as a comparison
   * shows them. Leaves out what is not printed as text, and what is not in force.
   */
  private static void words(List<Element> inline, Op op, Words words) {
    for (var element : inline) {
      switch (element.name()) {
        case T, NUMBER -> words.add(op, attribute(element, V));
        case EOL -> words.add(op, "\n");
        case QUOTE -> {
          words.add(op, attribute(element, START_QUOTE));
          words(element.children(), op, words);
          words.add(op, attribute(element, END_QUOTE));
        }
        case MATH ->
            element.children().stream()
                .filter(child -> Element.PREFIXED_MATH.equals(child.name()))
                .forEach(child -> {
                  var text = new StringBuilder();
                  mathText(child, text);
                  words.add(op, text.toString());
                });
        case "diff:ins" -> words(element.children(), Op.INSERT, words);
        case "diff:del" -> words(element.children(), Op.DELETE, words);
        case FOOTNOTE_REF, DELETED, IMG, TAG -> {
          // Not printed as text, or not in force
        }
        default -> words(element.children(), op, words);
      }
    }
  }

  /**
   * Adds the lines of the blocks to {@code words}: a paragraph, the number and heading of an
   * occurrence, a formula. Each line ends with a line feed.
   */
  private static void lines(List<Element> blocks, Words words) {
    for (var element : blocks) {
      switch (element.name()) {
        case P -> {
          words(element.children(), Op.EQUAL, words);
          words.add(Op.EQUAL, "\n");
        }
        case OCCURRENCE -> {
          child(element, NUM)
              .ifPresent(num -> {
                words(num.children(), Op.EQUAL, words);
                words.add(Op.EQUAL, " ");
              });
          for (var title : List.of(HEADING, SUBHEADING)) {
            child(element, title)
                .ifPresent(heading -> {
                  words(heading.children(), Op.EQUAL, words);
                  words.add(Op.EQUAL, "\n");
                });
          }
          lines(content(element), words);
        }
        case MATH -> {
          words(List.of(element), Op.EQUAL, words);
          words.add(Op.EQUAL, "\n");
        }
        case DELETED, TAG, FOOTNOTES, CAPTION -> {
          // Not in force, or not the occurrence's wording
        }
        default -> lines(element.children(), words);
      }
    }
  }

  /**
   * Runs of words, each as a comparison shows it. A run follows a run that is in another edit
   * otherwise.
   */
  private static final class Words {
    private final List<OpenRun> open = new ArrayList<>();

    void add(Op op, String text) {
      if (text.isEmpty()) {
        return;
      }
      var last = open.isEmpty() ? null : open.getLast();
      if (last != null && last.op() == op) {
        last.text().append(text);
      } else {
        open.add(new OpenRun(op, new StringBuilder(text)));
      }
    }

    /** Returns the words before the change: all but the inserted ones. */
    String before() {
      return join(Op.INSERT);
    }

    /** Returns the words after the change: all but the deleted ones. */
    String after() {
      return join(Op.DELETE);
    }

    private String join(Op without) {
      var text = new StringBuilder();
      open.stream().filter(run -> run.op() != without).forEach(run -> text.append(run.text()));
      return text.toString();
    }

    /** Returns the runs, without the line feed that ends the last line. */
    List<Run> runs() {
      var found = new ArrayList<Run>();
      open.forEach(run -> found.add(new Run(run.op(), run.text().toString())));
      if (!found.isEmpty() && found.getLast().text().endsWith("\n")) {
        var last = found.removeLast();
        var text = last.text().substring(0, last.text().length() - 1);
        if (!text.isEmpty()) {
          found.add(new Run(last.op(), text));
        }
      }
      return found;
    }

    /** A run of words, which grows while the next words are in the same edit as it is. */
    private record OpenRun(Op op, StringBuilder text) {}
  }

  private static void html(List<Element> inline, StringBuilder html) {
    for (var element : inline) {
      switch (element.name()) {
        case T, NUMBER -> html.append(escape(attribute(element, V)));
        case EOL -> html.append("<br>");
        case EMPHASIS -> {
          var kind = attribute(element, KIND);
          var typeface = TYPEFACES.get(kind);
          wrap(
              element,
              html,
              typeface == null ? "span" : typeface,
              typeface == null ? " class=\"" + escape(kind) + "\"" : "");
        }
        case DATE, DOC_DATE -> {
          var date = element.attribute(AttributeNames.DATE);
          wrap(element, html, "time", date == null ? "" : " datetime=\"" + escape(date) + "\"");
        }
        case QUOTE -> {
          html.append(escape(attribute(element, START_QUOTE)));
          html(element.children(), html);
          html.append(escape(attribute(element, END_QUOTE)));
        }
        case FOOTNOTE_REF ->
            html.append("<sup><a href=\"")
                .append(escape(attribute(element, HREF)))
                .append("\">")
                .append(escape(attribute(element, MARKER)))
                .append("</a></sup>");
        case REF -> {
          var href = element.attribute(HREF);
          if (href != null && RefKind.URI.equals(element.attribute(KIND))) {
            wrap(element, html, "a", " href=\"" + escape(href) + "\"");
          } else {
            wrap(element, html, "cite", "");
          }
        }
        case SPAN ->
            wrap(element, html, "span", " lang=\"" + escape(attribute(element, XML_LANG)) + "\"");
        case IMG ->
            html.append("<img alt=\"\" data-file=\"")
                .append(escape(attribute(element, SRC)))
                .append("\">");
        case MATH ->
            element.children().stream()
                .filter(child -> Element.PREFIXED_MATH.equals(child.name()))
                .forEach(child -> mathml(child, html, false));
        case CHANGED -> wrap(element, html, "span", tagAttributes(element));
        case DELETED -> wrap(element, html, "s", tagAttributes(element));
        case "diff:ins" -> wrap(element, html, "ins", "");
        case "diff:del" -> wrap(element, html, "del", "");
        case TAG -> {
          // The paragraph gives it
        }
        default -> html(element.children(), html);
      }
    }
  }

  private static void wrap(Element element, StringBuilder html, String name, String attributes) {
    html.append('<').append(name).append(attributes).append('>');
    html(element.children(), html);
    html.append("</").append(name).append('>');
  }

  /**
   * Returns the attributes that name the act and the modification of the tag of {@code element}.
   */
  private static String tagAttributes(Element element) {
    return " data-act=\""
        + escape(attribute(element, AMENDING_ACT))
        + "\" data-modification=\""
        + escape(attribute(element, MODIFICATION))
        + "\"";
  }

  // ----------------------------------------------------------------------------------- MathML

  private static void mathText(Element math, StringBuilder text) {
    text.append(math.text());
    math.children().forEach(child -> mathText(child, text));
  }

  private static void mathml(Element element, StringBuilder html, boolean block) {
    var name = element.name().substring(element.name().indexOf(':') + 1);
    html.append('<').append(name);
    if (MATH.equals(name)) {
      html.append(" xmlns=\"").append(MATHML).append('"');
      if (block && !element.attributes().containsKey("display")) {
        html.append(" display=\"block\"");
      }
    }
    element.attributes().entrySet().stream()
        .sorted(Map.Entry.comparingByKey())
        .forEach(attribute ->
            html.append(' ')
                .append(attribute.getKey())
                .append("=\"")
                .append(escape(attribute.getValue()))
                .append('"'));
    html.append('>').append(escape(element.text()));
    element.children().forEach(child -> mathml(child, html, block));
    html.append("</").append(name).append('>');
  }

  /** Returns {@code text} with the characters that HTML gives a meaning escaped. */
  static String escape(String text) {
    var escaped = new StringBuilder(text.length());
    for (var i = 0; i < text.length(); i++) {
      var c = text.charAt(i);
      switch (c) {
        case '&' -> escaped.append("&amp;");
        case '<' -> escaped.append("&lt;");
        case '>' -> escaped.append("&gt;");
        case '"' -> escaped.append("&quot;");
        default -> escaped.append(c);
      }
    }
    return escaped.toString();
  }
}
