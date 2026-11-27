// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import gg.jte.Content;

/**
 * A problem type of the API, as its documentation shows it.
 *
 * @param name its name, which is its anchor on the page. For example, {@code text-failed}.
 * @param description what its template writes: when the API answers with it, and an example
 */
public record ApiTermView(String name, Content description) {}
