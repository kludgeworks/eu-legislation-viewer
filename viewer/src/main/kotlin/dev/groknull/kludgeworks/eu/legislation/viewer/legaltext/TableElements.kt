// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Table
import org.jetbrains.compose.web.dom.TagElement
import org.jetbrains.compose.web.dom.Td
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Th
import org.jetbrains.compose.web.dom.Tr

/** The writers for tables, their cells and row groups, and folded rows. */
internal val tableElements: List<OwnElement> =
    listOf(
        OwnElement("table") { LegalTable(it) },
        OwnElement("td") { TableCell(it) },
        OwnElement("rowGroup") { RowGroup(it) },
        OwnElement("rowGroup/num") { RowGroupNum(it) },
        OwnElement("diff/rows") { FoldedRows(it) },
    )

/** Writes a scrollable table with its footnotes below the frame. */
@Composable
private fun LegalTable(element: Element) {
    Div({ classes("table-frame") }) {
        Table({ classes("table") }) {
            LegalChildren(element) { it.name() != "footnotes" }
        }
    }
    LegalChildren(element) { it.name() == "footnotes" }
}

@Composable
private fun TableCell(element: Element) {
    if (element.attribute("header") == "true") {
        Th({ cellAttributes(element) }) { LegalChildren(element) }
    } else {
        Td({ cellAttributes(element) }) { LegalChildren(element) }
    }
}

private fun AttrsScope<*>.cellAttributes(element: Element) {
    element.attribute("colspan")?.let { attr("colspan", it) }
    element.attribute("rowspan")?.let { attr("rowspan", it) }
    element.attribute("cell")?.let { attr("data-cell", it) }
}

private val rowGroupTitleNames = setOf("num", "heading", "subheading")
private val rowGroupRowNames = setOf("tr", "rowGroup", "diff:rows")

@Composable
private fun RowGroup(element: Element) {
    if (element.children().any { it.name() in rowGroupTitleNames }) {
        Tr({ classes("row-group-heading") }) {
            Th({ element.attribute("columns")?.let { attr("colspan", it) } }) {
                LegalChildren(element) { it.name() in rowGroupTitleNames }
            }
        }
    }
    LegalChildren(element) { it.name() in rowGroupRowNames }
}

@Composable
private fun RowGroupNum(element: Element) {
    Span({ classes("num") }) { LegalChildren(element) }
    Text(" ")
}

/** Writes the button that replaces the fold with the unchanged rows. */
@Composable
private fun FoldedRows(element: Element) {
    Tr({ classes("rows-fold") }) {
        Td({ element.attribute("columns")?.let { attr("colspan", it) } }) {
            Button({
                type(ButtonType.Button)
                element.attribute("href")?.let { attr("hx-get", it) }
                attr("hx-target", "closest tr")
                attr("hx-swap", "outerHTML")
            }) {
                ViewerSays("fold.rows", element.attribute("rows"))
                Span({ classes("rows-show") }) {
                    Text(" · ")
                    TagElement<HTMLElement>("u", null) { ViewerSays("fold.rows.show") }
                }
            }
        }
    }
}

@Composable
private fun ViewerSays(
    key: String,
    rows: String? = null,
) {
    TagElement<HTMLElement>("viewer-says", {
        attr("data-key", key)
        rows?.let { attr("data-rows", it) }
    }, null)
}
