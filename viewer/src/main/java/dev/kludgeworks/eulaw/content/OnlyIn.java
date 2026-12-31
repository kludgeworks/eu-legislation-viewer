// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

/**
 * The only one of two texts that has a footnote, or a reference to one. No edit is around them,
 * because they are not words.
 */
public enum OnlyIn implements Coded {
  /** The later text. */
  LATER("ins"),

  /** The earlier text. */
  EARLIER("del");

  /** The attribute that has it. */
  public static final Choice<OnlyIn> KEY = new Choice<>(MarkChoice.ONLY, OnlyIn::of);

  private final String value;

  OnlyIn(String value) {
    this.value = value;
  }

  @Override
  public String value() {
    return value;
  }

  private static OnlyIn of(String text) {
    for (var each : values()) {
      if (each.value.equals(text)) {
        return each;
      }
    }
    throw new IllegalArgumentException("No OnlyIn " + text);
  }
}
