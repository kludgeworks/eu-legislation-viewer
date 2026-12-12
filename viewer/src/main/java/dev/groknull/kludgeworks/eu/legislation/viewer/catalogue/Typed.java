// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.util.Optional;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * What a reader typed to find an act: an identifier of the act, or words. {@link #read} reads the
 * text. It does not say whether an act has the identifier: the catalogue says that.
 */
@ValueObject
public sealed interface Typed {

  /**
   * An act by its ELI.
   *
   * @param eli the ELI
   */
  record ByEli(Eli eli) implements Typed {}

  /**
   * An act by its CELEX number.
   *
   * @param act the CELEX number
   */
  record ByCelex(ActIdentifier act) implements Typed {}

  /**
   * An act by the CELEX number of one of its consolidated texts. For example, {@code
   * 02015R1998-20260322}. The catalogue knows the act of a consolidated text ({@link
   * Acts#findByVersion}).
   *
   * @param celex the CELEX number of the consolidated text
   */
  record ByConsolidatedText(String celex) implements Typed {}

  /**
   * Words: a number, a citation or words of a title. For example, {@code 2015/1998} or {@code
   * Regulation (EU) 2016/679}.
   *
   * @param text the words, without the spaces at the start and at the end
   */
  record Words(String text) implements Typed {}

  /**
   * Returns what {@code text} is. The first form that matches wins:
   *
   * <ol>
   *   <li>An address of this viewer, with or without a host: {@code
   *       /eli/reg_impl/2015/1998/eng/after/32026R0449} is the ELI {@code reg_impl/2015/1998}.
   *   <li>An ELI address, {@code http://data.europa.eu/eli/reg_impl/2015/1998/oj}, with or without
   *       {@code /oj}.
   *   <li>An address of EUR-Lex: by ELI, {@code
   *       https://eur-lex.europa.eu/eli/reg_impl/2015/1998/oj}, or by CELEX number, {@code
   *       https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:32015R1998}. The CELEX number
   *       can be that of a consolidated text.
   *   <li>A CELEX number, {@code 32015R1998}, or that of a consolidated text, {@code
   *       02015R1998-20260322}, with or without {@code CELEX:}.
   *   <li>An ELI path, {@code reg_impl/2015/1998}.
   *   <li>Else, words.
   * </ol>
   *
   * <p>Returns empty if {@code text} has no character but spaces.
   */
  static Optional<Typed> read(String text) {
    return TypedReader.read(text);
  }
}
