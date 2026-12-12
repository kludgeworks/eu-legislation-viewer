// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Table
import org.jetbrains.compose.web.dom.Tbody
import org.jetbrains.compose.web.dom.Td
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Th
import org.jetbrains.compose.web.dom.Tr

/** The tables, their cells and their row groups. */
internal val tableElements: List<OwnElement> =
    listOf(
        Ported("table") { LegalTable(it) },
        Ported("td") { TableCell(it) },
        Ported("rowGroup") { RowGroup(it) },
        Ported("rowGroup/num") { RowGroupNum(it) },
    )

/** Writes a scrollable table with its footnotes below the frame. */
@Composable
internal fun LegalTable(element: Element) {
    Div({ classes("table-frame") }) {
        Table({ classes("table") }) {
            val children = element.children()
            var start = 0
            for ((index, child) in children.withIndex()) {
                if (child.name() == "caption") {
                    TableRows(children.subList(start, index))
                    Dispatched(child, parent = "table")
                    start = index + 1
                }
            }
            TableRows(children.subList(start, children.size))
        }
    }
    LegalChildren(element) { it.name() == "footnotes" }
}

/** Writes a run of rows in a tbody: the section that a parser would insert around them. */
@Composable
private fun TableRows(children: List<Element>) {
    val inside = children.filterNot { it.name() == "footnotes" }
    if (inside.any(::writesTableRow)) {
        Tbody { inside.forEach { Dispatched(it, parent = "table") } }
    } else {
        inside.forEach { Dispatched(it, parent = "table") }
    }
}

/** Returns whether the element contributes a row, including a heading or row in a nested group. */
private fun writesTableRow(element: Element): Boolean =
    when (element.name()) {
        "tr", "diff:rows" -> true
        "rowGroup" -> element.children().any { it.name() in rowGroupTitleNames || writesTableRow(it) }
        else -> false
    }

/** Writes a header or data cell with the spans and cell identifier supplied by the element. */
@Composable
internal fun TableCell(element: Element) {
    if (element.attribute("header") == "true") {
        Th({ cellAttributes(element) }) { LegalChildren(element) }
    } else {
        Td({ cellAttributes(element) }) { LegalChildren(element) }
    }
}

/** Copies the optional attributes shared by header and data cells. */
private fun AttrsScope<*>.cellAttributes(element: Element) {
    element.attribute("colspan")?.let { attr("colspan", it) }
    element.attribute("rowspan")?.let { attr("rowspan", it) }
    element.attribute("cell")?.let { attr("data-cell", it) }
}

/** The children that share a row group heading cell. */
private val rowGroupTitleNames = setOf("num", "heading", "subheading")

/** Writes the optional heading row followed by the rows and nested groups in source order. */
@Composable
internal fun RowGroup(element: Element) {
    if (element.children().any { it.name() in rowGroupTitleNames }) {
        RowGroupHeading(element)
    }
    LegalChildren(element) { it.name() == "tr" || it.name() == "rowGroup" || it.name() == "diff:rows" }
}

/** Writes the heading cell across the specified number of columns. */
@Composable
private fun RowGroupHeading(element: Element) {
    Tr({ classes("row-group-heading") }) {
        Th({ element.attribute("columns")?.let { attr("colspan", it) } }) {
            LegalChildren(element) { it.name() in rowGroupTitleNames }
        }
    }
}

/** Writes a row group number with the space that follows it. */
@Composable
internal fun RowGroupNum(element: Element) {
    Span({ classes("num") }) { LegalChildren(element) }
    Text(" ")
}
