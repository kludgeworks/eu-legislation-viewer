// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Comment;
import org.jsoup.nodes.DataNode;
import org.jsoup.nodes.DocumentType;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.parser.Parser;
import org.jsoup.parser.Tag;
import org.jspecify.annotations.Nullable;

/**
 * Compares parsed HTML from Compose and JTE.
 *
 * <ul>
 *   <li>Ignores whitespace-only text with a line break between tags.
 *   <li>Compares each run of whitespace as one space outside {@code pre}, {@code textarea}, {@code
 *       script}, and {@code style}.
 *   <li>Ignores a space at the edge of a block, or next to a block: a browser does not show it.
 *   <li>Compares whitespace inside those elements exactly.
 *   <li>Compares attributes in any order.
 *   <li>Treats a self-closing empty SVG shape like one with an end tag.
 *   <li>Compares the doctype without regard to case.
 *   <li>Returns the original content of each {@code pre} for exact checks.
 * </ul>
 *
 * <p>Legal text is content: its whitespace is significant. {@link #assertSameLegalText} compares
 * each of its text nodes exactly, and forgives only the order of attributes.
 */
public final class HtmlParity {
  private static final Pattern INDENTATION = Pattern.compile("\\s*\\R\\s*");
  private static final Pattern WHITESPACE = Pattern.compile("\\s+");
  private static final Set<String> EXACT = Set.of("pre", "textarea", "script", "style");
  private static final Set<String> SVG_SHAPES =
      Set.of("circle", "ellipse", "line", "path", "polygon", "polyline", "rect");

  private HtmlParity() {}

  /** Compares two HTML fragments. */
  public static void assertSameHtml(String actual, String expected) {
    assertSameHtml(
        Jsoup.parseBodyFragment(actual).body(), Jsoup.parseBodyFragment(expected).body());
  }

  /**
   * Compares two fragments of legal text. Each text node is compared as it is, whitespace and
   * whitespace-only nodes too. Attributes are compared in any order.
   */
  public static void assertSameLegalText(String actual, String expected) {
    assertSameTree(
        Jsoup.parseBodyFragment(actual).body(), Jsoup.parseBodyFragment(expected).body(), true);
  }

  /** Compares two complete documents, with their doctype and head. */
  public static void assertSameDocument(String actual, String expected) {
    assertSameHtml(Jsoup.parse(actual), Jsoup.parse(expected));
  }

  static void assertSameHtml(Element actual, Element expected) {
    assertSameTree(actual, expected, false);
  }

  /** Returns the source between each {@code pre} start tag and end tag. */
  public static List<String> rawPreContents(String html) {
    return Parser.htmlParser().setTrackPosition(true).parseInput(html, "").select("pre").stream()
        .map(pre -> html.substring(pre.sourceRange().endPos(), pre.endSourceRange().startPos()))
        .toList();
  }

  private static void assertSameTree(Node actual, Node expected, boolean exact) {
    assertThat(actual).isExactlyInstanceOf(expected.getClass());
    switch (actual) {
      case Element element -> {
        var expectedElement = (Element) expected;
        assertThat(element.tagName()).isEqualTo(expectedElement.tagName());
        assertThat(element.tag().namespace()).isEqualTo(expectedElement.tag().namespace());
        assertThat(element.attributes())
            .as("attributes of <%s>", element.tagName())
            .isEqualTo(expectedElement.attributes());
        if (!emptySvgShape(element) || !emptySvgShape(expectedElement)) {
          assertThat(element.tag().isEmpty()).isEqualTo(expectedElement.tag().isEmpty());
          assertThat(element.tag().is(Tag.SeenSelfClose))
              .isEqualTo(expectedElement.tag().is(Tag.SeenSelfClose));
        }

        boolean exactChildren = exact || EXACT.contains(element.normalName());
        var actualChildren = children(element, exactChildren);
        var expectedChildren = children(expectedElement, exactChildren);
        assertThat(actualChildren.size())
            .as("number of children of <%s>", element.tagName())
            .isEqualTo(expectedChildren.size());
        for (int i = 0; i < actualChildren.size(); i++) {
          assertSameTree(actualChildren.get(i), expectedChildren.get(i), exactChildren);
        }
      }
      case TextNode text ->
          assertThat(text(text, exact)).isEqualTo(text((TextNode) expected, exact));
      case DataNode data ->
          assertThat(data.getWholeData()).isEqualTo(((DataNode) expected).getWholeData());
      case Comment comment ->
          assertThat(comment.getData()).isEqualTo(((Comment) expected).getData());
      case DocumentType doctype ->
          assertThat(doctype.outerHtml()).isEqualToIgnoringCase(expected.outerHtml());
      default -> assertThat(actual.outerHtml()).isEqualTo(expected.outerHtml());
    }
  }

  /** An svg or a math element is in a line of text, although the parser calls it a block. */
  private static boolean htmlBlock(Element element) {
    return element.isBlock() && Parser.NamespaceHtml.equals(element.tag().namespace());
  }

  private static boolean emptySvgShape(Element element) {
    return element.childNodeSize() == 0
        && Parser.NamespaceSvg.equals(element.tag().namespace())
        && SVG_SHAPES.contains(element.normalName());
  }

  private static List<Node> children(Element parent, boolean exact) {
    return exact
        ? parent.childNodes()
        : parent.childNodes().stream().filter(node -> !indentation(node)).toList();
  }

  private static boolean indentation(Node node) {
    if (!(node instanceof TextNode text) || !INDENTATION.matcher(text.getWholeText()).matches()) {
      return false;
    }
    var after = node.nextSibling();
    return switch (node.previousSibling()) {
      case null -> after instanceof Element;
      case DocumentType ignored -> after instanceof Element;
      case Element ignored -> after == null || after instanceof Element;
      default -> false;
    };
  }

  private static String text(TextNode node, boolean exact) {
    var whole = node.getWholeText();
    if (exact) {
      return whole;
    }
    var collapsed = WHITESPACE.matcher(whole).replaceAll(" ");
    if (atBlockEdge(node.previousSibling(), node)) {
      collapsed = collapsed.stripLeading();
    }
    if (atBlockEdge(node.nextSibling(), node)) {
      collapsed = collapsed.stripTrailing();
    }
    return collapsed;
  }

  /** Whether the neighbour of a text is a block, or the text is at the edge of its block. */
  private static boolean atBlockEdge(@Nullable Node neighbour, TextNode node) {
    return switch (neighbour) {
      case null -> node.parent() instanceof Element parent && htmlBlock(parent);
      case Element element -> htmlBlock(element);
      default -> false;
    };
  }
}
