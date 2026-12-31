// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

/** The name of an attribute that a comparison adds to a text. Legal-text does not have them. */
public enum MarkAttribute implements AttributeKey {
  /** The number of the change that an occurrence shows. */
  CHANGE("change"),

  /** The kind of the change that an occurrence shows. */
  CHANGE_KIND("changeKind"),

  /** The id of a row or a cell of a compared table. */
  CELL("cell"),

  /**
   * The attribute of a footnote, or of a reference to a footnote, that only one of the two texts
   * has. Its value is "ins" or "del". The marker of a footnote and a reference to a footnote are
   * not words, so no edit is around them. With the attribute, a page can show them only with the
   * text that has them.
   */
  ONLY("diff"),

  /** The id of a footnote on a page that shows it more than one time. */
  NOTE_ID("diff:note-id"),

  /** The address of the footnote with a {@link #NOTE_ID} that a reference is to. */
  NOTE_HREF("diff:note-href"),

  /** Marks an occurrence: "whole" if the occurrences in it show too, else "own". */
  CONTENT("diff:content"),

  /** Marks a container of occurrences with its position among the children of its parent. */
  CONTAINER("diff:container"),

  /** Marks what only the earlier text has: a deleted piece, occurrence or list. */
  EARLIER("diff:earlier"),

  /** Marks a deleted block with its position among the own blocks of the earlier occurrence. */
  WAS("diff:was"),

  /** Marks the footnotes that the comparison of an occurrence shows under it. */
  NOTES("diff:notes"),

  /** The number of rows that a fold stands for. */
  ROWS("rows"),

  /** The number of the table of a fold in the occurrence. */
  TABLE("table"),

  /** The number of the first row of a fold in its table. */
  FIRST("first"),

  /** The number of the last row of a fold in its table. */
  LAST("last");

  private final String value;

  MarkAttribute(String value) {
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
