// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext

import androidx.compose.runtime.Composable
import dev.kludgeworks.eulaw.content.Element
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.TagElement
import org.jetbrains.compose.web.dom.Text
import kotlinx.browser.dom.Element as DomElement

/**
 * Writes [element] as [row] specifies. A tag can contain children, text or nothing.
 * A value can write bare text, and a hidden row emits no output.
 */
@Composable
internal fun RowElement(
    row: Rows.Row,
    element: Element,
) {
    when (row) {
        is Rows.Tag -> {
            val copy = LocalOmitSourceIds.current
            TagElement<DomElement>(row.name(), { row.attributes().forEach { writeAttribute(it, element, copy) } }) {
                when (row.body()) {
                    Rows.Body.CHILDREN -> LegalChildren(element)
                    Rows.Body.TEXT -> if (element.text().isNotEmpty()) Text(element.text())
                    Rows.Body.NOTHING -> Unit
                }
            }
        }

        is Rows.Void -> {
            TagElement<DomElement>(row.name(), null, null)
        }

        is Rows.Value -> {
            element.written(row.from())?.let { Text(it.value()) }
        }

        is Rows.Hidden -> {}
    }
}

/** Writes [attribute], omitting a missing copied value, and an id in a [copy]; keeps the start of an ending. */
private fun AttrsScope<*>.writeAttribute(
    attribute: Rows.Attribute,
    element: Element,
    copy: Boolean,
) {
    if (copy && attribute.name() == "id") return
    when (attribute) {
        is Rows.Fixed -> {
            attr(attribute.name(), attribute.value())
        }

        is Rows.Copied -> {
            element.written(attribute.from())?.let { address(attribute.name(), it.value()) }
        }

        is Rows.Ending -> {
            val ending = element.written(attribute.from())?.value().orEmpty()
            attr(attribute.name(), attribute.start() + ending)
        }
    }
}
