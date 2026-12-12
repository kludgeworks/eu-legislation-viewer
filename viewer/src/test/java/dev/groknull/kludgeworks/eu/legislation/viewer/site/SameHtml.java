// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Comment;
import org.jsoup.nodes.DataNode;
import org.jsoup.nodes.DocumentType;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.parser.Parser;
import org.jsoup.parser.Tag;

/**
 * Compares parsed HTML, for the tests of the Kotlin views.
 *
 * <p>Legal text is content: its whitespace is significant. {@link #assertSameLegalText} compares
 * each of its text nodes exactly, and forgives only the order of attributes, and an empty SVG shape
 * that closes itself in one and has an end tag in the other.
 */
public final class SameHtml {
  private static final Set<String> SVG_SHAPES =
      Set.of("circle", "ellipse", "line", "path", "polygon", "polyline", "rect");

  private SameHtml() {}

  /**
   * Compares two fragments of legal text. Each text node is compared as it is, whitespace and
   * whitespace-only nodes too. Attributes are compared in any order.
   */
  public static void assertSameLegalText(String actual, String expected) {
    assertSameTree(
        Jsoup.parseBodyFragment(actual).body(), Jsoup.parseBodyFragment(expected).body());
  }

  /** Returns the source between each {@code pre} start tag and end tag. */
  public static List<String> rawPreContents(String html) {
    return Parser.htmlParser().setTrackPosition(true).parseInput(html, "").select("pre").stream()
        .map(pre -> html.substring(pre.sourceRange().endPos(), pre.endSourceRange().startPos()))
        .toList();
  }

  private static void assertSameTree(Node actual, Node expected) {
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
        var actualChildren = element.childNodes();
        var expectedChildren = expectedElement.childNodes();
        assertThat(actualChildren.size())
            .as("number of children of <%s>", element.tagName())
            .isEqualTo(expectedChildren.size());
        for (int i = 0; i < actualChildren.size(); i++) {
          assertSameTree(actualChildren.get(i), expectedChildren.get(i));
        }
      }
      case TextNode text ->
          assertThat(text.getWholeText()).isEqualTo(((TextNode) expected).getWholeText());
      case DataNode data ->
          assertThat(data.getWholeData()).isEqualTo(((DataNode) expected).getWholeData());
      case Comment comment ->
          assertThat(comment.getData()).isEqualTo(((Comment) expected).getData());
      case DocumentType doctype ->
          assertThat(doctype.outerHtml()).isEqualToIgnoringCase(expected.outerHtml());
      default -> assertThat(actual.outerHtml()).isEqualTo(expected.outerHtml());
    }
  }

  private static boolean emptySvgShape(Element element) {
    return element.childNodeSize() == 0
        && Parser.NamespaceSvg.equals(element.tag().namespace())
        && SVG_SHAPES.contains(element.normalName());
  }
}
