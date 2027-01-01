// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext

import androidx.compose.runtime.Composable
import dev.kludgeworks.eulaw.content.AttributeName.COLSPAN
import dev.kludgeworks.eulaw.content.AttributeName.COLUMNS
import dev.kludgeworks.eulaw.content.AttributeName.HEADER
import dev.kludgeworks.eulaw.content.AttributeName.ROWSPAN
import dev.kludgeworks.eulaw.content.Element
import dev.kludgeworks.eulaw.content.ElementName.FOOTNOTES
import dev.kludgeworks.eulaw.content.ElementName.ROW_GROUP
import dev.kludgeworks.eulaw.content.ElementName.TR
import dev.kludgeworks.eulaw.content.MarkAttribute
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Table
import org.jetbrains.compose.web.dom.Td
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Th
import org.jetbrains.compose.web.dom.Tr

/** Writes a scrollable table with its footnotes below the frame. */
@Composable
internal fun LegalTable(element: Element) {
    Div({ classes("table-frame") }) {
        Table({ classes("table") }) {
            LegalChildren(element) { it.name() != FOOTNOTES }
        }
    }
    LegalChildren(element) { it.name() == FOOTNOTES }
}

@Composable
internal fun TableCell(element: Element) {
    if (element.attribute(HEADER) == "true") {
        Th({ cellAttributes(element) }) { LegalChildren(element) }
    } else {
        Td({ cellAttributes(element) }) { LegalChildren(element) }
    }
}

private fun AttrsScope<*>.cellAttributes(element: Element) {
    element.attribute(COLSPAN)?.let { attr("colspan", it) }
    element.attribute(ROWSPAN)?.let { attr("rowspan", it) }
    element.attribute(MarkAttribute.CELL)?.let { attr("data-cell", it) }
}

private val rowGroupRowNames = setOf(TR, ROW_GROUP)

@Composable
internal fun RowGroup(element: Element) {
    if (element.children().any { it.name() in Element.TITLES }) {
        Tr({ classes("row-group-heading") }) {
            Th({ element.attribute(COLUMNS)?.let { attr("colspan", it) } }) {
                LegalChildren(element) { it.name() in Element.TITLES }
            }
        }
    }
    LegalChildren(element) { it.name() in rowGroupRowNames }
}

@Composable
internal fun RowGroupNum(element: Element) {
    Span({ classes("num") }) { LegalChildren(element) }
    Text(" ")
}
