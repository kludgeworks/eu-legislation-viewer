// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue;

import org.jmolecules.ddd.annotation.ValueObject;

/** A type of act of secondary law, by its letter in a CELEX number. */
@ValueObject
public enum CelexType {
  /** A regulation, for example 32015R1998. */
  REGULATION("R"),

  /** A directive, for example 32013L0036. */
  DIRECTIVE("L"),

  /** A decision, for example 32006D0944. */
  DECISION("D");

  private final String letter;

  CelexType(String letter) {
    this.letter = letter;
  }

  /** Returns whether {@code text} is its letter. */
  public boolean isLetter(String text) {
    return letter.equals(text);
  }
}
