// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.TagElement
import org.jetbrains.compose.web.dom.Text
import kotlinx.browser.dom.Element as DomElement

/**
 * Writes [element] as [row] says: a tag around its children, its text or nothing; a tag with no
 * end; the value of an attribute as text; or nothing. A MathML tag is its local name (`mi`).
 */
@Composable
internal fun RowElement(
    row: Rows.Row,
    element: Element,
) {
    when (row) {
        is Rows.Tag -> {
            val omitSourceIds = LocalOmitSourceIds.current
            TagElement<DomElement>(row.name(), { row.attributes().forEach { attribute(it, element, omitSourceIds) } }) {
                when (row.body()) {
                    Rows.Body.CHILDREN -> {
                        LegalChildren(element)
                    }

                    Rows.Body.TEXT -> {
                        if (element.text().isNotEmpty()) Text(element.text())
                    }

                    Rows.Body.NOTHING -> {}
                }
            }
        }

        is Rows.Void -> {
            TagElement<DomElement>(row.name(), null, null)
        }

        is Rows.Value -> {
            element.attribute(row.from())?.let { Text(it) }
        }

        is Rows.Hidden -> {}
    }
}

/** Writes [attribute] of a row's tag, with its value from [element]. */
private fun AttrsScope<*>.attribute(
    attribute: Rows.Attribute,
    element: Element,
    earlier: Boolean,
) {
    if (earlier && attribute.name() == "id") return
    when (attribute) {
        is Rows.Fixed -> value(attribute.name(), attribute.value())
        is Rows.Copied -> element.attribute(attribute.from())?.let { value(attribute.name(), it) }
        is Rows.Ending -> value(attribute.name(), attribute.start() + element.attribute(attribute.from()).orEmpty())
    }
}

/** Writes the attribute [name] with [value], using class tokens and the legal address policy. */
private fun AttrsScope<*>.value(
    name: String,
    value: String,
) {
    when (name) {
        "class" -> legalClasses(value)
        "href", "src" -> attr(name, legalAddress(value))
        else -> attr(name, value)
    }
}

/** Adds the CSS class tokens in [value]. */
internal fun AttrsScope<*>.legalClasses(value: String) {
    classes(value.split(' ', '\t', '\n', '\r', '\u000C').filter { it.isNotEmpty() })
}
