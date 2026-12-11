// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

/**
 * The sections that one module gives to the documentation of the API. A module declares them as a
 * bean, and the documentation page collects the beans of all modules.
 *
 * @property sections the resources and the problem types of the module.
 */
public class ApiDocSections(
    sections: List<ApiDocSection>,
) {
    public val sections: List<ApiDocSection> = sections.toList()
}
