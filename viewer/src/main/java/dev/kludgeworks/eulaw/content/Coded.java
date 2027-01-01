// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

/** A value that legal-text or a comparison writes as one of a fixed list of words. */
@FunctionalInterface
public interface Coded {

  /** Returns the word, for example {@code article}. For code that writes a text or a page. */
  String value();
}
