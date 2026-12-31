// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

import com.fasterxml.jackson.annotation.JsonKey;

/**
 * The name of an attribute. The attributes of legal-text are in {@link AttributeName}, which comes
 * from the schema, so a name that legal-text does not have does not compile.
 */
public sealed interface AttributeKey permits AttributeName, MarkAttribute, ForeignAttribute {

  /** Returns the name as the legal-text JSON has it, for example {@code eId}. */
  @JsonKey
  String value();

  /**
   * Returns the name that the legal-text JSON writes as {@code value} in an element {@code of}. The
   * attributes of MathML have no prefix, so only their element tells them from the others.
   *
   * @throws IllegalArgumentException if it has no prefix and neither legal-text nor a comparison
   *     has it
   */
  static AttributeKey of(Name of, String value) {
    if (of instanceof MathName) {
      return new ForeignAttribute(value);
    }
    var name = KnownNames.ATTRIBUTES.get(value);
    if (name != null) {
      return name;
    }
    if (value.indexOf(':') < 0) {
      throw new IllegalArgumentException("Legal-text has no attribute " + value);
    }
    return new ForeignAttribute(value);
  }
}
