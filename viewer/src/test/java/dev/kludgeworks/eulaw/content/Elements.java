// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds elements for tests from names as the legal-text JSON writes them. It refuses a name that
 * neither legal-text nor a comparison has.
 */
public final class Elements {
  private Elements() {}

  /** Returns an element. See {@link Element}. */
  public static Element element(
      String name, Map<String, String> attributes, List<Element> children, String text) {
    var of = Name.of(name);
    var keys = new HashMap<AttributeKey, Written>();
    attributes.forEach((key, value) -> keys.put(AttributeKey.of(of, key), new Written(value)));
    return new Element(of, keys, children, text);
  }
}
