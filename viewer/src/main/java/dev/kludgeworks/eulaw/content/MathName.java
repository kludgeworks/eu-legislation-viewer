// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The name of an element of MathML. The schema of legal-text does not list them.
 *
 * @param local the name without a prefix, as HTML has it. For example, {@code mi}, which the
 *     legal-text JSON writes as {@code m:mi}.
 */
@ValueObject
public record MathName(String local) implements Name {
  static final String PREFIX = "m:";

  /** A formula. */
  public static final MathName MATH = new MathName("math");

  @Override
  public String value() {
    return PREFIX + local;
  }

  @Override
  public String toString() {
    return value();
  }
}
