// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * The comparison that an address of the API names: the act, the dates of the two versions and the
 * language, {@code /api/acts/{celex}/comparisons/{from}..{to}/texts/{language}}. For example,
 * {@code /api/acts/32015R1998/comparisons/2016-02-29..2017-06-07/texts/eng}.
 *
 * <p>The address can also have the two days of the law that the comparison is of, in its query,
 * where a day is not the first day of its version. For example, {@code ?toDay=2017-06-03}: the text
 * of 7 June 2017 shows the law on 3 June 2017.
 *
 * <p>A handler of the API under such an address takes it as an argument, and an assembler gives it
 * to a handler to make a link ({@link ApiComparisonAddressResolver}).
 *
 * @param act the CELEX number of the act
 * @param from the date of the earlier version
 * @param to the date of the later version
 * @param language the language
 * @param fromDay the earlier day of the law, or null where it is {@code from}
 * @param toDay the later day of the law, or null where it is {@code to}
 */
record ApiComparisonAddress(
    ActIdentifier act,
    LocalDate from,
    LocalDate to,
    Language language,
    @Nullable LocalDate fromDay,
    @Nullable LocalDate toDay) {

  /** Makes the address of a comparison of the law on the first days of its two versions. */
  ApiComparisonAddress(ActIdentifier act, LocalDate from, LocalDate to, Language language) {
    this(act, from, to, language, null, null);
  }

  /**
   * Makes the address of the comparison of the law on {@code fromDay} with the law on {@code
   * toDay}, at the versions that start on {@code from} and on {@code to}. A day that is the first
   * day of its version is not kept apart.
   */
  static ApiComparisonAddress on(
      ActIdentifier act,
      LocalDate from,
      LocalDate to,
      Language language,
      LocalDate fromDay,
      LocalDate toDay) {
    return new ApiComparisonAddress(
        act,
        from,
        to,
        language,
        from.equals(fromDay) ? null : fromDay,
        to.equals(toDay) ? null : toDay);
  }

  /** Returns the earlier day of the law. */
  LocalDate earlier() {
    return fromDay == null ? from : fromDay;
  }

  /** Returns the later day of the law. */
  LocalDate later() {
    return toDay == null ? to : toDay;
  }
}
