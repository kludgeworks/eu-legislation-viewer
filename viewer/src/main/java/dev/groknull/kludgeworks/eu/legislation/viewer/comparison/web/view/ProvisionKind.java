// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.util.Arrays;
import java.util.Optional;

/**
 * The kinds of provision that the words of the viewer name. The bundle has the noun of each kind
 * ({@code provision.kind}), in the language of the page. The name of a provision does not take a
 * word from the legal text: the text has "ANNEX I" and "ANNEX II", and the name is "Annexes I and
 * II".
 */
enum ProvisionKind {
  PARAGRAPH("par"),
  SUBPARAGRAPH("sub"),
  RECITAL("rct"),
  CITATION("cit"),
  INDENT("idt"),
  DEFINITION("def"),
  ARTICLE("art"),
  ANNEX("anx"),
  APPENDIX("app"),
  PART("prt"),
  TITLE("tis"),
  CHAPTER("cpt"),
  SECTION("sct"),
  SUBSECTION("sbs"),
  PROTOCOL("pro"),
  POINT("pnt");

  /**
   * The code of this kind in an eId, before the number. For example, {@code cpt} in {@code cpt_II}.
   * The codes are those of the EU table of subdivisions, the same in each language.
   */
  private final String code;

  ProvisionKind(String code) {
    this.code = code;
  }

  /**
   * Returns the kind that the text calls {@code kind}. A kind with no noun of its own is a point.
   */
  static ProvisionKind of(String kind) {
    return Arrays.stream(values())
        .filter(each -> each.name().equalsIgnoreCase(kind))
        .findFirst()
        .orElse(POINT);
  }

  /**
   * Returns the kind that the last part of {@code eId} has the code of. For example, a chapter for
   * {@code tis_I/cpt_II}. Empty where the code is of no kind that the bundle names: {@code
   * anx/level_ATTACHMENT-1-A} has the word of its heading in its eId, not a code.
   */
  static Optional<ProvisionKind> coded(String eId) {
    var last = eId.substring(eId.lastIndexOf('/') + 1);
    var code = last.contains("_") ? last.substring(0, last.indexOf('_')) : last;
    return Arrays.stream(values()).filter(each -> each.code.equals(code)).findFirst();
  }

  /** Returns the noun of {@code count} provisions of this kind. For example, "indents". */
  Message noun(int count) {
    return Message.of("provision.kind").with("kind", this).with("count", count);
  }

  /**
   * Returns the noun of {@code count} provisions of this kind, as the first word of a name. For
   * example, "Points".
   */
  Message first(int count) {
    return Message.of("provision.kind.first").with("kind", this).with("count", count);
  }
}
