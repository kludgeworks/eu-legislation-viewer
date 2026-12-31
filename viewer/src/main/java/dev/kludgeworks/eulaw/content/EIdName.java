// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The name of a kind of provision in a segment of an eId, as the converter writes it. For example,
 * {@code art} in {@code art_3/par_2}.
 */
@ValueObject
public enum EIdName {
  /** An article. */
  ARTICLE("art"),

  /** A paragraph. */
  PARAGRAPH("par"),

  /** A subparagraph. */
  SUBPARAGRAPH("sub"),

  /** A subparagraph of an article without numbered paragraphs. */
  UNNUMBERED("unp"),

  /** A point. */
  POINT("pnt"),

  /** An indent. */
  INDENT("idt"),

  /** An annex. */
  ANNEX("anx"),

  /** An appendix. */
  APPENDIX("app"),

  /** A part. */
  PART("prt"),

  /** A title that divides an act. */
  TITLE("tis"),

  /** A chapter. */
  CHAPTER("cpt"),

  /** A chapter, by its other name. */
  CHAPTER_CHP("chp"),

  /** A section. */
  SECTION("sct"),

  /** A level of an annex. */
  LEVEL("level"),

  /** A level that is a part. */
  LEVEL_PART("level_PART"),

  /** A level that is a chapter. */
  LEVEL_CHAPTER("level_CHAPTER"),

  /** A level that is a section. */
  LEVEL_SECTION("level_SECTION"),

  /** A level that is an attachment. */
  LEVEL_ATTACHMENT("level_ATTACHMENT");

  private static final String LEVEL_WITH_A_NAME = "level_";

  private final String value;

  EIdName(String value) {
    this.value = value;
  }

  /** Returns the start of a segment with this name, up to its number. For example, {@code art_}. */
  public String prefix() {
    return value + (value.startsWith(LEVEL_WITH_A_NAME) ? "-" : "_");
  }

  /** Returns the segment with this name and {@code number}. For example, {@code art_3}. */
  public String numbered(String number) {
    return prefix() + number;
  }

  /** Returns whether {@code segment} has this name, with a number or without one. */
  public boolean names(String segment) {
    return segment.equals(value) || segment.startsWith(prefix());
  }
}
