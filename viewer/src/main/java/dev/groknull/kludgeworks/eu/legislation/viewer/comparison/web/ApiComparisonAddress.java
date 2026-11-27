// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;

/**
 * The comparison that an address of the API names: the act, the dates of the two versions and the
 * language, {@code /api/acts/{celex}/comparisons/{from}..{to}/texts/{language}}. For example,
 * {@code /api/acts/32015R1998/comparisons/2016-02-29..2017-06-07/texts/eng}.
 *
 * <p>A handler of the API under such an address takes it as an argument, and an assembler gives it
 * to a handler to make a link ({@link ApiComparisonAddressResolver}).
 *
 * @param act the CELEX number of the act
 * @param from the date of the earlier version
 * @param to the date of the later version
 * @param language the language
 */
record ApiComparisonAddress(ActIdentifier act, LocalDate from, LocalDate to, Language language) {}
