// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content.model;

import static dev.kludgeworks.eulaw.content.ElementNames.HEADING;
import static dev.kludgeworks.eulaw.content.ElementNames.LEGAL_TEXT;
import static dev.kludgeworks.eulaw.content.ElementNames.NUM;
import static dev.kludgeworks.eulaw.content.ElementNames.SUBHEADING;
import static dev.kludgeworks.eulaw.content.ElementNames.TAG;

import dev.kludgeworks.eulaw.content.Element;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.xml.XMLConstants;
import net.sf.saxon.s9api.QName;
import net.sf.saxon.s9api.XdmNode;
import net.sf.saxon.s9api.XdmNodeKind;

/**
 * What the content model knows of the legal-text schema.
 *
 * <ul>
 *   <li>Its namespaces, and the names they give to elements and attributes in JSON. A name is
 *       local, or prefixed, for example {@code m:math} or {@code xml:lang}.
 *   <li>That text is never mixed with elements. Text is only in an element of its own, {@code t}.
 *       Thus whitespace between elements is only the indentation of the writer of the file.
 *   <li>What an occurrence holds before its content, and the attributes that an element must have.
 * </ul>
 */
final class LegalText {

  static final String NAMESPACE = "https://kludgeworks.groknull.dev/ns/legal-text/1";

  /**
   * The other namespaces that a legal text uses, by the prefix that their names have in JSON. For
   * example, {@code m} in {@code m:math}.
   */
  static final Map<String, String> NAMESPACES =
      Map.of(
          "m", "http://www.w3.org/1998/Math/MathML",
          "xml", XMLConstants.XML_NS_URI,
          "xsi", XMLConstants.W3C_XML_SCHEMA_INSTANCE_NS_URI);

  private LegalText() {}

  /** What an occurrence holds before its content. */
  private static final Set<String> OCCURRENCE_PARTS = Set.of(TAG, NUM, HEADING, SUBHEADING);

  /** Returns what an occurrence holds after its number, headings and tag. */
  static List<Element> content(Element occurrence) {
    return occurrence.children().stream()
        .filter(child -> !OCCURRENCE_PARTS.contains(child.name()))
        .toList();
  }

  /** Returns the first child {@code name} of {@code element}, or none if it has none. */
  static Optional<Element> child(Element element, String name) {
    return element.children().stream().filter(child -> child.name().equals(name)).findFirst();
  }

  /**
   * Returns the attribute {@code name} of {@code element}, which the schema requires.
   *
   * @throws IllegalArgumentException if it has none
   */
  static String attribute(Element element, String name) {
    var value = element.attribute(name);
    if (value == null) {
      throw new IllegalArgumentException(element.name() + " has no " + name);
    }
    return value;
  }

  static boolean isRoot(XdmNode el) {
    return new QName(NAMESPACE, LEGAL_TEXT).equals(el.getNodeName());
  }

  /**
   * Returns the child elements of an element. It refuses anything else except whitespace, for
   * example text beside elements, comments or processing instructions.
   */
  static List<XdmNode> elements(XdmNode el) {
    var out = new ArrayList<XdmNode>();
    for (var child : el.children()) {
      switch (child.getNodeKind()) {
        case ELEMENT -> out.add(child);
        case TEXT -> {
          if (!child.getStringValue().isBlank()) {
            throw new IllegalArgumentException(
                "Text beside elements in "
                    + elementName(el.getNodeName())
                    + ": "
                    + child.getStringValue().strip());
          }
        }
        default ->
            throw new IllegalArgumentException(
                "A " + child.getNodeKind() + " in " + elementName(el.getNodeName()));
      }
    }
    return out;
  }

  static boolean hasElements(XdmNode el) {
    for (var child : el.children()) {
      if (child.getNodeKind() == XdmNodeKind.ELEMENT) {
        return true;
      }
    }
    return false;
  }

  static String elementName(QName name) {
    var uri = name.getNamespace();
    return NAMESPACE.equals(uri) ? name.getLocalName() : prefix(uri) + ":" + name.getLocalName();
  }

  static String attributeName(QName name) {
    var uri = name.getNamespace();
    return uri.isEmpty() ? name.getLocalName() : prefix(uri) + ":" + name.getLocalName();
  }

  private static String prefix(String uri) {
    return NAMESPACES.entrySet().stream()
        .filter(e -> e.getValue().equals(uri))
        .findFirst()
        .map(Map.Entry::getKey)
        .orElseThrow(
            () -> new IllegalArgumentException("A namespace legal-text doesn't use: " + uri));
  }
}
