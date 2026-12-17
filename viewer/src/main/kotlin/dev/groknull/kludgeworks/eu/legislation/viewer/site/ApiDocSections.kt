// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

/** The sections one module provides as a bean for the API documentation. */
public class ApiDocSections(
    sections: List<ApiDocSection>,
) {
    public val sections: List<ApiDocSection> = sections.toList()
}
