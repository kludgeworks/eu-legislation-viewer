// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

/**
 * A string of data that a message shows as code: a reference that the reader copies. In HTML it is
 * in a {@code code} element. In the text of an attribute it shows as it is.
 *
 * @param data the data
 */
public record Code(String data) {}
