// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import gg.jte.Content;

/**
 * A resource of the API, as its documentation shows it.
 *
 * @param id its anchor on the page, for example {@code act}
 * @param title its title, for example "Act"
 * @param html what its template writes: its members, its links and its examples
 */
public record ApiResourceView(String id, String title, Content html) {}
