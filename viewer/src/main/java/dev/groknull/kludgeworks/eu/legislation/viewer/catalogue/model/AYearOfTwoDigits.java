// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import java.util.OptionalInt;
import org.springframework.core.annotation.Order;

/**
 * The rule point "which year a number in a citation can be". The facts are the number, as the
 * reader typed it. The answer is the year that the number can be, or empty if it can be no year.
 * The Official Journal wrote the years until 1998 with two digits. {@link Citations} asks it.
 */
@Kludgement(group = RuleGroup.SEARCH, name = "a-year-of-two-digits")
public interface AYearOfTwoDigits extends Rule<String, OptionalInt> {

  /** A number of four digits is the year. */
  @Order(10)
  final class FourDigits implements AYearOfTwoDigits {
    @Override
    public boolean supports(String typed) {
      return typed.length() == 4;
    }

    @Override
    public OptionalInt answer(String typed) {
      return OptionalInt.of(Integer.parseInt(typed));
    }
  }

  /** A number of two digits is a year from 1900 to 1999. */
  @Order(20)
  final class TwoDigits implements AYearOfTwoDigits {
    @Override
    public boolean supports(String typed) {
      return typed.length() == 2;
    }

    @Override
    public OptionalInt answer(String typed) {
      return OptionalInt.of(1900 + Integer.parseInt(typed));
    }
  }

  /** A number of one digit or of three digits is no year. */
  @Order(30)
  final class NoYear implements AYearOfTwoDigits {
    @Override
    public OptionalInt answer(String typed) {
      return OptionalInt.empty();
    }
  }
}
