// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext

import androidx.compose.runtime.Composable
import dev.kludgeworks.eulaw.content.AttributeNames.COLSPAN
import dev.kludgeworks.eulaw.content.AttributeNames.COLUMNS
import dev.kludgeworks.eulaw.content.AttributeNames.HEADER
import dev.kludgeworks.eulaw.content.AttributeNames.ROWSPAN
import dev.kludgeworks.eulaw.content.Element
import dev.kludgeworks.eulaw.content.ElementNames.FOOTNOTES
import dev.kludgeworks.eulaw.content.ElementNames.ROW_GROUP
import dev.kludgeworks.eulaw.content.ElementNames.TABLE
import dev.kludgeworks.eulaw.content.ElementNames.TD
import dev.kludgeworks.eulaw.content.ElementNames.TR
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Table
import org.jetbrains.compose.web.dom.Td
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Th
import org.jetbrains.compose.web.dom.Tr

/** The writers for tables, their cells and row groups. */
internal val tableElements: List<OwnElement> =
    listOf(
        OwnElement(TABLE) { LegalTable(it) },
        OwnElement(TD) { TableCell(it) },
        OwnElement(ROW_GROUP) { RowGroup(it) },
        OwnElement("rowGroup/num") { RowGroupNum(it) },
    )

/** Writes a scrollable table with its footnotes below the frame. */
@Composable
private fun LegalTable(element: Element) {
    Div({ classes("table-frame") }) {
        Table({ classes("table") }) {
            LegalChildren(element) { it.name() != FOOTNOTES }
        }
    }
    LegalChildren(element) { it.name() == FOOTNOTES }
}

@Composable
private fun TableCell(element: Element) {
    if (element.attribute(HEADER) == "true") {
        Th({ cellAttributes(element) }) { LegalChildren(element) }
    } else {
        Td({ cellAttributes(element) }) { LegalChildren(element) }
    }
}

private fun AttrsScope<*>.cellAttributes(element: Element) {
    element.attribute(COLSPAN)?.let { attr("colspan", it) }
    element.attribute(ROWSPAN)?.let { attr("rowspan", it) }
    element.attribute("cell")?.let { attr("data-cell", it) }
}

private val rowGroupRowNames = setOf(TR, ROW_GROUP)

@Composable
private fun RowGroup(element: Element) {
    if (element.children().any { it.name() in titleNames }) {
        Tr({ classes("row-group-heading") }) {
            Th({ element.attribute(COLUMNS)?.let { attr("colspan", it) } }) {
                LegalChildren(element) { it.name() in titleNames }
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
