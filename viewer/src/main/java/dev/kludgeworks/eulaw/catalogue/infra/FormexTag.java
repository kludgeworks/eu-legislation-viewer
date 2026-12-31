// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue.infra;

import org.jspecify.annotations.Nullable;

/** An element of Formex that {@link EnactedDates} reads. */
enum FormexTag {
  /** The main publication of an act. */
  DOC_MAIN_PUB("DOC.MAIN.PUB"),

  /** The reference to a file. */
  REF_PHYS("REF.PHYS"),

  /** Quoted provisions, which are not the act's own. */
  QUOT_S("QUOT.S"),

  /** The enacting terms. */
  ENACTING_TERMS("ENACTING.TERMS"),

  /** An article. */
  ARTICLE("ARTICLE"),

  /** The title of an article, with its number. */
  TI_ART("TI.ART"),

  /** A numbered paragraph. */
  PARAG("PARAG"),

  /** The number of a paragraph. */
  NO_PARAG("NO.PARAG"),

  /** A subparagraph. */
  ALINEA("ALINEA"),

  /** A date. */
  DATE("DATE");

  private final String tag;

  FormexTag(String tag) {
    this.tag = tag;
  }

  /** Returns the element that Formex writes as {@code tag}, or null if the reader needs no such. */
  static @Nullable FormexTag of(String tag) {
    for (var each : values()) {
      if (each.tag.equals(tag)) {
        return each;
      }
    }
    return null;
  }
}
