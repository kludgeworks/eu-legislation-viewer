// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable

/**
 * Prose of the documentation of the API that an author wrote in English, outside the sections: for
 * example the conventions of the API. It is not from the bundle by design.
 *
 * @property content writes the prose. It gets the examples of the API.
 */
public class ApiDocProse(
    public val content: @Composable (ApiExamples) -> Unit,
)
