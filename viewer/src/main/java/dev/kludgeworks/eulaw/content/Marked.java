// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

/** How much of an occurrence a comparison shows. */
public enum Marked implements Coded {
  /** The occurrences in it show too. */
  WHOLE("whole"),

  /** Only its own content. */
  OWN("own");

  /** The attribute that has it. */
  public static final Choice<Marked> KEY = new Choice<>(MarkChoice.CONTENT, Marked::of);

  private final String value;

  Marked(String value) {
    this.value = value;
  }

  @Override
  public String value() {
    return value;
  }

  private static Marked of(String text) {
    for (var each : values()) {
      if (each.value.equals(text)) {
        return each;
      }
    }
    throw new IllegalArgumentException("No Marked " + text);
  }
}
