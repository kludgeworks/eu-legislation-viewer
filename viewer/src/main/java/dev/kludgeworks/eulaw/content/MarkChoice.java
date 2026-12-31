// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

/** The name of an attribute that a comparison adds, whose value is one of a fixed list. */
public enum MarkChoice implements AttributeKey {
  /** The attribute of {@link OnlyIn}. */
  ONLY("diff"),

  /** The attribute of {@link Marked}. */
  CONTENT("diff:content");

  private final String value;

  MarkChoice(String value) {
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
