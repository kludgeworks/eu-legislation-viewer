// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The name of an attribute that the schema of legal-text does not list: an attribute of MathML, or
 * one with a prefix. For example, {@code display} or {@code xsi:schemaLocation}.
 */
@ValueObject
public record ForeignAttribute(String value) implements AttributeKey {
  @Override
  public String toString() {
    return value;
  }
}
