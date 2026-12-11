// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HandbookContents
import dev.groknull.kludgeworks.eu.legislation.viewer.site.PageContents
import kotlinx.browser.dom.HTMLDivElement
import org.jetbrains.compose.web.dom.Article
import org.jetbrains.compose.web.dom.AttrBuilderContext
import org.jetbrains.compose.web.dom.Div

/**
 * Writes a page of reference as a handbook: the [contents] in a column that stays in view, beside
 * the [content] in a column of reading width. The About page and the documentation of the API have
 * the same contents in the same place, so the page does not move between them.
 */
@Composable
internal fun Handbook(
    contents: HandbookContents,
    attrs: AttrBuilderContext<HTMLDivElement>? = null,
    content: @Composable () -> Unit,
) {
    Div({
        classes("handbook-page")
        attrs?.invoke(this)
    }) {
        PageContents({ classes("beside") }) { HandbookContents(contents) }
        Article({ classes("reference") }) { content() }
    }
}
