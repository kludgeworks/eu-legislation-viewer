// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TypedReader;
import java.util.Optional;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * What a reader typed to find an act: an identifier of the act, or words. It does not say whether
 * an act has the identifier: the catalogue says that.
 */
public sealed interface Typed {

  /** An act by its ELI. */
  @ValueObject
  record ByEli(Eli eli) implements Typed {}

  /** An act by its CELEX number. */
  @ValueObject
  record ByCelex(ActIdentifier act) implements Typed {}

  /**
   * An act by the CELEX number of one of its consolidated texts, for example {@code
   * 02015R1998-20260322} ({@link Acts#findByVersion}).
   */
  @ValueObject
  record ByConsolidatedText(String celex) implements Typed {}

  /**
   * Words: a number, a citation or words of a title. The search reads a citation ({@link
   * Searches#numbered}).
   *
   * @param text the words, without the spaces at the start and at the end
   */
  @ValueObject
  record Words(String text) implements Typed {}

  /**
   * Returns what {@code text} is. The first form that matches wins:
   *
   * <ol>
   *   <li>An address of this viewer, with or without a host ({@link ActAddress#parse}).
   *   <li>An ELI address of the Publications Office, with or without {@code /oj}.
   *   <li>An address of EUR-Lex, by ELI or by a CELEX number in its query.
   *   <li>A CELEX number, of an act or of a consolidated text, with or without {@code CELEX:}.
   *   <li>An ELI path, for example {@code reg_impl/2015/1998}.
   *   <li>Else, words.
   * </ol>
   *
   * <p>Returns empty if {@code text} has no character but spaces.
   */
  static Optional<Typed> read(String text) {
    return TypedReader.read(text);
  }
}
