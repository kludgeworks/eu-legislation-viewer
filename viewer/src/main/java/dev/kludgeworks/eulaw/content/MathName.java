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

  /** A fraction. */
  public static final MathName MFRAC = new MathName("mfrac");

  /** An identifier. */
  public static final MathName MI = new MathName("mi");

  /** A number. */
  public static final MathName MN = new MathName("mn");

  /** An operator. */
  public static final MathName MO = new MathName("mo");

  /** A base with a sign over it. */
  public static final MathName MOVER = new MathName("mover");

  /** A root with an index. */
  public static final MathName MROOT = new MathName("mroot");

  /** A row of parts. */
  public static final MathName MROW = new MathName("mrow");

  /** A square root. */
  public static final MathName MSQRT = new MathName("msqrt");

  /** A base with a subscript. */
  public static final MathName MSUB = new MathName("msub");

  /** A base with a subscript and a superscript. */
  public static final MathName MSUBSUP = new MathName("msubsup");

  /** A base with a superscript. */
  public static final MathName MSUP = new MathName("msup");

  /** Words in a formula. */
  public static final MathName MTEXT = new MathName("mtext");

  /** A base with a sign under it. */
  public static final MathName MUNDER = new MathName("munder");

  /** A base with a sign under it and one over it. */
  public static final MathName MUNDEROVER = new MathName("munderover");

  @Override
  public String value() {
    return PREFIX + local;
  }

  @Override
  public String toString() {
    return value();
  }
}
