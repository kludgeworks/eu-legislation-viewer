// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;

/**
 * The act and the language that an address of the API names: {@code
 * /api/acts/{celex}/…/{language}}. For example, {@code /api/acts/32015R1998/history/texts/eng}
 * names Implementing Regulation 2015/1998 in English.
 *
 * <p>A handler of the API under such an address takes it as an argument, and an assembler gives it
 * to a handler to make a link ({@link ApiActAddressResolver}).
 *
 * @param act the CELEX number of the act
 * @param language the language
 */
record ApiActAddress(ActIdentifier act, Language language) {}
