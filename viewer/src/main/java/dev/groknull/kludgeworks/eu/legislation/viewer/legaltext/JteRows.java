// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import gg.jte.html.HtmlTemplateOutput;
import gg.jte.runtime.TemplateUtils;
import org.jspecify.annotations.Nullable;

/**
 * Writes a row of {@link Rows} with jte, for {@link LegalRenderer}. jte escapes each value of the
 * element, as it does in a template.
 */
final class JteRows {

  private JteRows() {}

  /** Writes {@code element} as {@code row} says. */
  static void write(Rows.Row row, Element element, LegalRenderer html, HtmlTemplateOutput out) {
    switch (row) {
      case Rows.Hidden hidden -> {}
      case Rows.Void empty -> out.writeContent("<" + empty.name() + ">");
      case Rows.Value value -> {
        out.setContext("html", null);
        out.writeUserContent(element.attribute(value.from()));
      }
      case Rows.Tag tag -> {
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
      Rows.Attribute attribute, String tag, Element element, HtmlTemplateOutput out) {
    switch (attribute) {
      case Rows.Fixed fixed -> out.writeContent(" " + fixed.name() + "=\"" + fixed.value() + "\"");
      case Rows.Copied copied -> {
        var value = element.attribute(copied.from());
        if (TemplateUtils.isAttributeRendered(value)) {
          value(" " + copied.name() + "=\"", tag, copied.name(), value, out);
        }
      }
      case Rows.Ending ending ->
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
}
