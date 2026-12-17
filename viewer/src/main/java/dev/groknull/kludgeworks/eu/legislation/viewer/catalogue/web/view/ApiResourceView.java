// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

/**
 * A resource of the API, as the contents of the documentation list it.
 *
 * @param id its anchor on the page, for example {@code act}
 * @param title its title, for example "Act"
 */
public record ApiResourceView(String id, String title) {}
