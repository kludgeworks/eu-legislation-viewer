// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element

/**
 * Writes [element] and everything in it: its row of [Rows], or its own composable ([OwnElement]).
 * The `legalText` element of a text writes the whole text.
 * Legal text comes from XML, which has no NUL, and a carriage return is written as a character reference.
 *
 * A composable of the legal text adds no wrapper element: it can write siblings, or bare text. This
 * is the one exception to the rule that a component writes one root.
 */
@Composable
public fun LegalText(element: Element) {
    Dispatched(element, parent = null)
}

/**
 * Writes the children of [element] that [filter] keeps, in order, each as a child of [element]. For
 * example, a composable writes the num and the heading of a row group apart from its rows.
 */
@Composable
public fun LegalChildren(
    element: Element,
    filter: (Element) -> Boolean = { true },
) {
    val parent = element.name()
    val historyTag = LocalHistoryTag.current
    val provision =
        when (parent) {
            "occurrence" -> occurrenceId(element)
            "preface", "longTitle" -> "title"
            else -> null
        }
    val firstTag = element.children().firstOrNull { it.name() == "tag" }
    for (child in element.children()) {
        if (filter(child)) {
            val control = if (child === firstTag && provision != null) historyTag?.invoke(provision) else null
            if (control == null) Dispatched(child, parent) else control()
        }
    }
}

/** Writes [element] in [parent] with its row or its own composable. */
@Composable
internal fun Dispatched(
    element: Element,
    parent: String?,
) {
    EarlierContent(element) {
        when (val how = how(parent, element.name())) {
            is ByRow -> RowElement(how.row, element)
            is Ported -> how.content(element)
            null -> throw UnknownLegalElement(element.name(), parent)
        }
    }
}

/** An element that has no row and no composable: the legal text does not have it. */
internal class UnknownLegalElement(
    name: String,
    parent: String?,
) : IllegalArgumentException(
        "No row and no composable for the legal-text element $name in ${parent ?: "no parent"}",
    )
