// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable

/**
 * A section of the documentation of the API: a resource or a problem type, with what it writes. A
 * module lists its sections in its `web` package and gives them as [ApiDocSections]. The
 * documentation page shows the sections of all modules. Its content is authored prose, in English.
 *
 * @property kind a resource or a problem type.
 * @property order the place of the section among the sections of its kind. The lowest is first.
 * @property id the anchor of the section on the page. For a problem type, it is its name.
 * @property title the title of the section. For a problem type, it is its name.
 * @property content writes the section. It gets the examples of the API.
 */
public class ApiDocSection(
    public val kind: Kind,
    public val order: Int,
    public val id: String,
    public val title: String,
    public val content: @Composable (ApiExamples) -> Unit,
) {
    /** What a section documents. */
    public enum class Kind {
        /** A resource of the API, with its members, its links and its examples. */
        RESOURCE,

        /** A problem type of the API, which its name identifies. */
        PROBLEM,
    }

    public companion object {
        /** Returns the section of a resource. */
        public fun resource(
            order: Int,
            id: String,
            title: String,
            content: @Composable (ApiExamples) -> Unit,
        ): ApiDocSection = ApiDocSection(Kind.RESOURCE, order, id, title, content)

        /** Returns the section of a problem type. Its name is its anchor and its title. */
        public fun problem(
            order: Int,
            name: String,
            content: @Composable (ApiExamples) -> Unit,
        ): ApiDocSection = ApiDocSection(Kind.PROBLEM, order, name, name, content)
    }
}
