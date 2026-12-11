// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;
import static org.jsoup.select.NodeFilter.FilterResult.CONTINUE;
import static org.jsoup.select.NodeFilter.FilterResult.REMOVE;

import java.util.Set;
import org.jsoup.nodes.DataNode;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.parser.Tag;

/** Compares parsed Compose and JTE output. */
final class HtmlParity {
  private static final Set<String> WHITESPACE_SENSITIVE =
      Set.of("pre", "textarea", "script", "style");

  private HtmlParity() {}

  static void assertSameHtml(Element actual, Element expected) {
    removeIndentation(actual);
    removeIndentation(expected);
    normalizeThemeIcons(expected);
    assertSameTree(actual, expected);
  }

  private static void normalizeThemeIcons(Element jte) {
    // JTE writes self-closing SVG shapes, while Compose writes explicit end tags.
    for (var element : jte.select("svg.icon > circle, svg.icon > rect, svg.icon > path")) {
      element.tag().clear(Tag.SeenSelfClose);
    }
  }

  /** Removes indentation emitted by the template and omitted by the composable. */
  private static void removeIndentation(Element root) {
    root.filter((node, depth) ->
        node instanceof TextNode text
                && text.isBlank()
                && node.parent() instanceof Element parent
                && (node.previousSibling() instanceof Element
                    || node.nextSibling() instanceof Element)
                && !preservesWhitespace(parent)
            ? REMOVE
            : CONTINUE);
  }

  private static boolean preservesWhitespace(Element element) {
    for (var ancestor = element; ancestor != null; ancestor = ancestor.parent()) {
      if (WHITESPACE_SENSITIVE.contains(ancestor.normalName())) {
        return true;
      }
    }
    return false;
  }

  private static void assertSameTree(Node actual, Node expected) {
    assertThat(actual).isExactlyInstanceOf(expected.getClass());
    if (actual instanceof Element actualElement && expected instanceof Element expectedElement) {
      var actualTag = actualElement.tag();
      var expectedTag = expectedElement.tag();
      assertThat(actualTag.name()).isEqualTo(expectedTag.name());
      assertThat(actualTag.namespace()).isEqualTo(expectedTag.namespace());
      assertThat(actualTag.isEmpty()).isEqualTo(expectedTag.isEmpty());
      assertThat(actualTag.is(Tag.SeenSelfClose)).isEqualTo(expectedTag.is(Tag.SeenSelfClose));
      // Compose serializes classes() last. Jsoup's Attributes equality ignores attribute order.
      assertThat(actualElement.attributes()).isEqualTo(expectedElement.attributes());
    } else if (actual instanceof TextNode actualText && expected instanceof TextNode expectedText) {
      assertThat(actualText.getWholeText()).isEqualTo(expectedText.getWholeText());
    } else if (actual instanceof DataNode actualData && expected instanceof DataNode expectedData) {
      assertThat(actualData.getWholeData()).isEqualTo(expectedData.getWholeData());
    } else {
      // Jsoup parses both doctype spellings as the same document type.
      assertThat(actual.outerHtml()).isEqualTo(expected.outerHtml());
    }

    assertThat(actual.childNodeSize())
        .as("children of <%s>", actual.nodeName())
        .isEqualTo(expected.childNodeSize());
    for (int i = 0; i < actual.childNodeSize(); i++) {
      assertSameTree(actual.childNode(i), expected.childNode(i));
    }
  }
}
