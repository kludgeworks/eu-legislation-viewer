// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The name of an attribute that the schema of legal-text does not list: an attribute of MathML, or
 * one with a prefix. For example, {@code display} or {@code xsi:schemaLocation}.
 */
@ValueObject
public record ForeignAttribute(String value) implements TextKey {
  /** Whether a formula is a block. */
  public static final ForeignAttribute DISPLAY = new ForeignAttribute("display");

  /** Whether a sign over or under is an accent. */
  public static final ForeignAttribute ACCENT = new ForeignAttribute("accent");

  /** Whether an operator is a fence, such as a bracket. */
  public static final ForeignAttribute FENCE = new ForeignAttribute("fence");

  /** Whether an operator is drawn large. */
  public static final ForeignAttribute LARGEOP = new ForeignAttribute("largeop");

  /** The style of an identifier, such as normal. */
  public static final ForeignAttribute MATHVARIANT = new ForeignAttribute("mathvariant");

  @Override
  public String toString() {
    return value;
  }
}
