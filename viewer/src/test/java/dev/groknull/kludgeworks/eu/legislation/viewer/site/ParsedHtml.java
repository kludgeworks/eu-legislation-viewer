// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Attribute;
import org.jsoup.nodes.Comment;
import org.jsoup.nodes.DataNode;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;

/**
 * HTML as a parser reads it, for a test that compares what a jte template and its Compose view
 * write. Both are parsed as a fragment of a body. The tree is written one node a line:
 *
 * <ul>
 *   <li>an element with its attributes in the order of their names, so the order in which each
 *       writes them does not count;
 *   <li>a text node outside {@code pre}, {@code textarea}, {@code script} and {@code style} with
 *       each run of spaces, tabs and line breaks as one space, as a browser shows it. Thus a
 *       template can wrap a line of prose, and a Compose view writes the same words with single
 *       spaces. The characters that an entity wrote are compared as characters;
 *   <li>a text node inside {@code pre}, {@code textarea}, {@code script} or {@code style} exactly,
 *       with its spaces and line breaks;
 *   <li>no text node of only spaces with a line break, outside those elements: that is the layout
 *       of a template between two elements, which a browser does not show. A text node of one
 *       space, for example between two inline elements, stays as one space.
 * </ul>
 *
 * </ul>
 */
public final class ParsedHtml {
  private static final Pattern LAYOUT = Pattern.compile("\\s*\\R\\s*");
  private static final Pattern SPACES = Pattern.compile("\\s+");
  private static final Set<String> EXACT = Set.of("pre", "textarea", "script", "style");
  private static final Pattern PRE = Pattern.compile("<pre[\\s>][^>]*>(.*?)</pre>", Pattern.DOTALL);

  private ParsedHtml() {}

  /** Returns the tree of {@code html}, one node a line. */
  public static String tree(String html) {
    var out = new StringBuilder();
    for (var node : Jsoup.parseBodyFragment(html).body().childNodes()) {
      write(node, 0, out);
    }
    return out.toString();
  }

  /**
   * Returns what is in each {@code pre} element of {@code html}, as it is written: the elements in
   * it with their tags, and the text with its line breaks, its spaces and its entities. A parser
   * can remove the first line break of a {@code pre}, so a test of the spaces reads the HTML as it
   * is written. The start tag of the {@code pre} is not in it: Compose and jte write its attributes
   * in a different order.
   */
  public static List<String> rawPreContents(String html) {
    return PRE.matcher(html).results().map(match -> match.group(1)).toList();
  }

  private static void write(Node node, int depth, StringBuilder out) {
    switch (node) {
      case TextNode text -> {
        var whole = text.getWholeText();
        if (exact(text)) {
          line(depth, out).append('"').append(shown(whole)).append("\"\n");
        } else if (!LAYOUT.matcher(whole).matches()) {
          line(depth, out).append('"').append(SPACES.matcher(whole).replaceAll(" ")).append("\"\n");
        }
      }
      case Element element -> {
        line(depth, out).append('<').append(element.tagName());
        element.attributes().asList().stream()
            .sorted(Comparator.comparing(Attribute::getKey))
            .forEach(attribute ->
                out.append(' ')
                    .append(attribute.getKey())
                    .append("=\"")
                    .append(shown(attribute.getValue()))
                    .append('"'));
        out.append(">\n");
        for (var child : element.childNodes()) {
          write(child, depth + 1, out);
        }
      }
      case Comment comment ->
          line(depth, out).append("<!--").append(shown(comment.getData())).append("-->\n");
      case DataNode data -> line(depth, out).append(shown(data.getWholeData())).append('\n');
      default -> line(depth, out).append(node.nodeName()).append('\n');
    }
  }

  /** Returns whether {@code node} is in an element whose text a browser shows as it is. */
  private static boolean exact(Node node) {
    for (var parent = node.parent(); parent != null; parent = parent.parent()) {
      if (EXACT.contains(parent.nodeName())) {
        return true;
      }
    }
    return false;
  }

  private static StringBuilder line(int depth, StringBuilder out) {
    return out.append("  ".repeat(depth));
  }

  /** Returns {@code text} on one line: a line break, a tab and a backslash as Java writes them. */
  private static String shown(String text) {
    return text.replace("\\", "\\\\")
        .replace("\n", "\\n")
        .replace("\r", "\\r")
        .replace("\t", "\\t");
  }
}
