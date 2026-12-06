// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * A tag of a consolidated text: the act that changed a part of the text, and what the act did. The
 * converter keeps the tags as legal-text {@code tag}, {@code changed} and {@code deleted}.
 *
 * @param act the amending act, as its CELEX. For example, {@code 32017R0815}.
 * @param modification what the act did
 * @param on the part of the occurrence that the tag is on
 */
@ValueObject
public record Tag(String act, Modification modification, On on) {

  /** Returns whether the tag is on a whole occurrence ({@link On#WHOLE}). */
  public boolean whole() {
    return on == On.WHOLE;
  }

  /** The part of an occurrence that a tag is on. */
  public enum On {
    /**
     * The whole occurrence: the tag is a {@code tag} child of the occurrence, or of a kept deletion
     * that holds occurrences. The act replaced, inserted or deleted the occurrence with all that is
     * in it.
     */
    WHOLE,
    /**
     * A table of the occurrence: the table itself, a group of its rows, a row or a cell. A caption
     * is not a part of the table here: it is words of the occurrence.
     */
    TABLE,
    /**
     * Another part of the occurrence that has no eId: a block, a paragraph without a number, some
     * words, or a kept deletion of words.
     */
    PART
  }
}
