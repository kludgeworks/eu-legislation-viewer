// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.OptionalInt;

/**
 * Which year a number in a citation can be. The answer is the year that the number can be, or empty
 * if it can be no year. The Official Journal wrote the years until 1998 with two digits.
 *
 * {@snippet lang="properties" file="catalogue/search.feature" region="a-year-of-two-digits"}
 *
 * @param typed the number, as the reader typed it
 */
public record AYearOfTwoDigits(String typed) implements Rule<OptionalInt> {

  @Override
  public OptionalInt answer() {
    return switch (typed.length()) {
      case 4 -> OptionalInt.of(Integer.parseInt(typed));
      case 2 -> OptionalInt.of(1900 + Integer.parseInt(typed));
      default -> OptionalInt.empty();
    };
  }
}
