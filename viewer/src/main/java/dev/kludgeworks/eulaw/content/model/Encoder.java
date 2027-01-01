// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content.model;

import dev.kludgeworks.eulaw.content.Element;
import java.io.ByteArrayOutputStream;
import java.util.Comparator;
import java.util.TreeMap;
import net.sf.saxon.s9api.Axis;
import net.sf.saxon.s9api.XdmNode;
import net.sf.saxon.s9api.XdmNodeKind;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.ObjectWriteContext;
import tools.jackson.core.json.JsonFactory;

/**
 * Writes a legal text as JSON, in the JsonML form (github.com/mckamey/jsonml): {@code [name,
 * {attributes}, child element…]}, or {@code [name, {attributes}, text]} for an element of text. The
 * names are as {@link LegalText} gives them. {@link Decoder} reads it back.
 *
 * <p>The same text always gives the same bytes: the attributes are written sorted by name, and the
 * whitespace between elements is left out. Thus the SHA-256 of the JSON tells whether a text
 * changed.
 */
public final class Encoder {
  private static final JsonFactory JSON = new JsonFactory();

  private Encoder() {}

  /**
   * Returns the encoded bytes of a text.
   *
   * @param legalText a legal-text document, or its element
   */
  public static byte[] encode(XdmNode legalText) {
    var root = legalText;
    if (root.getNodeKind() == XdmNodeKind.DOCUMENT) {
      root = LegalText.elements(root).getFirst();
    }
    if (!LegalText.isRoot(root)) {
      throw new IllegalArgumentException("Not legal-text: " + root.getNodeName().getClarkName());
    }
    var out = new ByteArrayOutputStream();
    try (var json = JSON.createGenerator(ObjectWriteContext.empty(), out)) {
      write(root, json);
    }
    return out.toByteArray();
  }

  /**
   * Writes an element as JSON, in the same form. An element that was read back from the JSON of a
   * text gives the same bytes again.
   */
  public static byte[] encode(Element element) {
    var out = new ByteArrayOutputStream();
    try (var json = JSON.createGenerator(ObjectWriteContext.empty(), out)) {
      write(element, json);
    }
    return out.toByteArray();
  }

  private static void write(Element element, JsonGenerator json) {
    json.writeStartArray();
    json.writeString(element.name().value());
    json.writeStartObject();
    element.attributes().entrySet().stream()
        .sorted(Comparator.comparing(attribute -> attribute.getKey().value()))
        .forEach(attribute -> {
          json.writeName(attribute.getKey().value());
          json.writeString(attribute.getValue().value());
        });
    json.writeEndObject();
    for (var child : element.children()) {
      write(child, json);
    }
    if (!element.text().isEmpty()) {
      json.writeString(element.text());
    }
    json.writeEndArray();
  }

  private static void write(XdmNode el, JsonGenerator json) {
    json.writeStartArray();
    var name = LegalText.elementName(el.getNodeName());
    json.writeString(name);
    var attributes = new TreeMap<String, String>();
    el.axisIterator(Axis.ATTRIBUTE)
        .forEachRemaining(
            a -> attributes.put(LegalText.attributeName(a.getNodeName()), a.getStringValue()));
    json.writeStartObject();
    for (var attribute : attributes.entrySet()) {
      json.writeName(attribute.getKey());
      json.writeString(attribute.getValue());
    }
    json.writeEndObject();
    if (LegalText.hasElements(el)) {
      for (var child : LegalText.elements(el)) {
        write(child, json);
      }
    } else {
      var text = new StringBuilder();
      for (var child : el.children()) {
        var kind = child.getNodeKind();
        if (kind != XdmNodeKind.TEXT) {
          throw new IllegalArgumentException("A " + kind + " in " + name);
        }
        text.append(child.getStringValue());
      }
      if (!text.isEmpty()) {
        json.writeString(text.toString());
      }
    }
    json.writeEndArray();
  }
}
