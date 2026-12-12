// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Del
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Swap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.U
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxGet
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxSwap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTarget
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.TagElement
import org.jetbrains.compose.web.dom.Td
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Tr

/** The deletions of a comparison and its folded rows. */
internal val diffElements: List<OwnElement> =
    listOf(
        Ported("diff/del") { DiffDeletion(it) },
        Ported("diff/rows") { FoldedRows(it) },
    )

/**
 * Writes the words that a comparison found deleted, where they stood: text, a formula or an image.
 * The images in it are those of the deleted side's text.
 */
@Composable
internal fun DiffDeletion(element: Element) {
    Del({ classes("diff") }) {
        CompositionLocalProvider(
            LocalDeleted provides true,
            LocalImageBinding provides LocalDeletedImageBinding.current,
        ) {
            LegalChildren(element)
        }
    }
}

/**
 * Writes the rows of a changed table that are the same in both texts, folded, across the columns
 * of the table. It has no words: the script writes them in the language of the reader. When the
 * reader opens it, htmx loads the rows from its address and puts them in its place.
 */
@Composable
internal fun FoldedRows(element: Element) {
    Tr({ classes("rows-fold") }) {
        Td({ element.attribute("columns")?.let { attr("colspan", it) } }) {
            Button({
                type(ButtonType.Button)
                element.attribute("href")?.let { hxGet(it) }
                hxTarget("closest tr")
                hxSwap(Swap.OuterHtml)
            }) {
                ViewerSays(Words.scriptKey("fold.rows")) { element.attribute("rows")?.let { data("rows", it) } }
                Span({ classes("rows-show") }) {
                    Text(" · ")
                    U { ViewerSays(Words.scriptKey("fold.rows.show")) {} }
                }
            }
        }
    }
}

/** Writes an empty `viewer-says` element with the script key [key] and the data that [more] adds. */
@Composable
private fun ViewerSays(
    key: String,
    more: AttrsScope<HTMLElement>.() -> Unit,
) {
    TagElement<HTMLElement>("viewer-says", {
        data("key", key)
        more()
    }, null)
}
