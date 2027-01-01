// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * The name of an element. The elements of legal-text are in {@link ElementName}, which comes from
 * the schema, so a name that legal-text does not have does not compile.
 */
public sealed interface Name permits ElementName, Mark, MathName {

  /** Returns the name as the legal-text JSON has it, for example {@code p} or {@code m:mi}. */
  @JsonValue
  String value();

  /**
   * Returns the name that the legal-text JSON writes as {@code value}.
   *
   * @throws IllegalArgumentException if neither legal-text nor a comparison has it
   */
  static Name of(String value) {
    if (value.startsWith(MathName.PREFIX)) {
      return new MathName(value.substring(MathName.PREFIX.length()));
    }
    var name = KnownNames.ELEMENTS.get(value);
    if (name == null) {
      throw new IllegalArgumentException("Legal-text has no element " + value);
    }
    return name;
  }
}
