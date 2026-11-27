// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;

/**
 * The text that an address of the API names: the act, the key of its version and the language,
 * {@code /api/acts/{celex}/versions/{key}/texts/{language}}. For example, {@code
 * /api/acts/32015R1998/versions/2026-10-01/texts/eng}.
 *
 * <p>A handler of the API under such an address takes it as an argument, and an assembler gives it
 * to a handler to make a link ({@link ApiActAddressResolver}).
 *
 * @param act the CELEX number of the act
 * @param version the key of the version, as {@link ApiActResources#key} writes it
 * @param language the language
 */
record ApiTextAddress(ActIdentifier act, String version, Language language) {}
