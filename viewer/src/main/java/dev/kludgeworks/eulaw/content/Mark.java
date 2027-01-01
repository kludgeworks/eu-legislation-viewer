// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

/** The name of an element that a comparison adds to a text. Legal-text does not have them. */
public enum Mark implements Name {
  /** What only the later text has. */
  INS("diff:ins"),

  /** What only the earlier text has. */
  DEL("diff:del"),

  /** A fold of rows, which stands for rows without an edit. */
  ROWS("diff:rows");

  private final String value;

  Mark(String value) {
    this.value = value;
  }

  @Override
  public String value() {
    return value;
  }

  @Override
  public String toString() {
    return value;
  }
}
