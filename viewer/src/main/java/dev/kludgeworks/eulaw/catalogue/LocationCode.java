// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue;

import dev.kludgeworks.eulaw.content.EIdName;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * A code of a {@link Location}, from Cellar's authority table {@code fd_370}. Each constant has the
 * name that Cellar writes.
 */
@ValueObject
public enum LocationCode {
  /** An article. */
  AR(EIdName.ARTICLE),

  /** A paragraph. */
  PA(EIdName.PARAGRAPH),

  /** A subparagraph. */
  ALN(EIdName.SUBPARAGRAPH, EIdName.UNNUMBERED),

  /** A point. */
  PO(EIdName.POINT),

  /** A point with a letter. */
  PTA(EIdName.POINT),

  /** A point. */
  PT(EIdName.POINT),

  /** A point. */
  PTI(EIdName.POINT),

  /** A section. */
  SCT(EIdName.POINT, EIdName.SECTION, EIdName.LEVEL_SECTION, EIdName.LEVEL),

  /** A section. */
  SECTION(EIdName.POINT, EIdName.SECTION, EIdName.LEVEL_SECTION, EIdName.LEVEL),

  /** A subsection. */
  SBS(EIdName.POINT, EIdName.LEVEL),

  /** A part. */
  PRT(EIdName.PART, EIdName.LEVEL_PART, EIdName.LEVEL),

  /** A part of an annex in some acts, and a paragraph of a point in others. */
  P(EIdName.PART, EIdName.LEVEL_PART),

  /** An indent. */
  TIRE(EIdName.INDENT),

  /** An annex. */
  AN(EIdName.ANNEX),

  /** A title. */
  TIT(EIdName.TITLE),

  /** A title. */
  TIS(EIdName.TITLE),

  /** A chapter. */
  CHA(EIdName.CHAPTER, EIdName.CHAPTER_CHP, EIdName.POINT, EIdName.LEVEL_CHAPTER),

  /** An appendix. */
  APP(EIdName.LEVEL_ATTACHMENT, EIdName.APPENDIX),

  /** Words: finer than our occurrences. */
  TXT,

  /** Words: finer than our occurrences. */
  TEXT,

  /** A sentence: finer than our occurrences. */
  FR,

  /** A line: finer than our occurrences. */
  L,

  /** A table: finer than our occurrences. */
  TAB,

  /** A table: finer than our occurrences. */
  TABL,

  /** A column of a table: finer than our occurrences. */
  COL,

  /** A footnote: finer than our occurrences. */
  FOOTNOTE,

  /** A figure: finer than our occurrences. */
  FIGURE;

  private static final Map<String, LocationCode> BY_NAME =
      Arrays.stream(values())
          .collect(Collectors.toUnmodifiableMap(Enum::name, Function.identity()));

  // List.of makes the names, and that list cannot change.
  @SuppressWarnings("ImmutableEnumChecker")
  private final List<EIdName> names;

  LocationCode(EIdName... names) {
    this.names = List.of(names);
  }

  /**
   * Returns the code that Cellar writes as {@code token}, or null if the viewer has no such code.
   */
  public static @Nullable LocationCode of(@Nullable String token) {
    return token == null ? null : BY_NAME.get(token);
  }

  /** Returns the names of its provisions in an eId, in the order tried. None if it is finer. */
  public List<EIdName> names() {
    return names;
  }

  /**
   * Returns whether it is finer than our occurrences. The location is then in the occurrence that
   * contains it.
   */
  public boolean finer() {
    return names.isEmpty();
  }
}
