// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable

/**
 * A resource or problem type in the API documentation.
 *
 * @property kind what the section documents.
 * @property order position among sections of the same kind, with the lowest first.
 * @property id the section anchor.
 * @property title the section heading.
 * @property content writes the section with the examples of the API.
 */
public class ApiDocSection(
    public val kind: Kind,
    public val order: Int,
    public val id: String,
    public val title: String,
    public val content: @Composable (ApiExamples) -> Unit,
) {
    public enum class Kind {
        RESOURCE,
        PROBLEM,
    }

    public companion object {
        public fun resource(
            order: Int,
            id: String,
            title: String,
            content: @Composable (ApiExamples) -> Unit,
        ): ApiDocSection = ApiDocSection(Kind.RESOURCE, order, id, title, content)

        public fun problem(
            order: Int,
            name: String,
            content: @Composable (ApiExamples) -> Unit,
        ): ApiDocSection = ApiDocSection(Kind.PROBLEM, order, name, name, content)
    }
}
