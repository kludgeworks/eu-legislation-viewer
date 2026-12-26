// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.OptionalInt;

/**
 * Which year a number in a citation can be. The answer is the year that the number can be, or empty
 * if it can be no year. The Official Journal wrote the years until 1998 with two digits. {@link
 * Citations} asks it.
 *
 * @param typed the number, as the reader typed it
 */
public record AYearOfTwoDigits(String typed) implements Rule<OptionalInt> {

  @Override
  public OptionalInt answer() {
    return switch (typed.length()) {
      // A number of four digits is the year.
      case 4 -> OptionalInt.of(Integer.parseInt(typed));
      // A number of two digits is a year from 1900 to 1999.
      case 2 -> OptionalInt.of(1900 + Integer.parseInt(typed));
      // A number of one digit or of three digits is no year.
      default -> OptionalInt.empty();
    };
  }
}
