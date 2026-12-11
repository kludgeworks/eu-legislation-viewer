// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.AttrBuilderContext
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/**
 * Writes [text] in the font of code, in a `span.mono`. For example, a path, a parameter or an
 * identifier in the prose of the documentation of the API.
 */
@Composable
public fun Mono(
    text: String,
    attrs: AttrBuilderContext<HTMLElement>? = null,
) {
    Span({
        classes("mono")
        attrs?.invoke(this)
    }) { Text(text) }
}
