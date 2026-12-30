// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue.web.view;

/**
 * A problem type of the API, as the contents of the documentation list it.
 *
 * @param name its name, which is its anchor on the page. For example, {@code text-failed}.
 */
public record ApiTermView(String name) {}
