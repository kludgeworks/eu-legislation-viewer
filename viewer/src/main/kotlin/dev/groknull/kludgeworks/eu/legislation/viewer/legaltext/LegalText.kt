// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element

/**
 * Writes [element] and its content using a row or a composable.
 * A legal-text composable can write siblings or bare text without a wrapper.
 */
@Composable
internal fun LegalText(element: Element) {
    Dispatched(element, parent = null)
}

/** Writes the children that [filter] keeps in order, using [element] as their parent. */
@Composable
internal fun LegalChildren(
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

/** Writes the [LocalInstead] entry of an occurrence unless [asItself] asks for its writer. */
@Composable
internal fun Dispatched(
    element: Element,
    parent: String?,
    asItself: Boolean = false,
) {
    val eId = if (asItself || element.name() != "occurrence") null else element.attribute("eId")
    val instead = eId?.let { LocalInstead.current[it] }
    if (instead != null) return instead(element)

    EarlierContent(element) {
        when (val choice = how(parent, element.name())) {
            is ByRow -> RowElement(choice.row, element)
            is OwnElement -> choice.content(element)
            null -> throw UnknownLegalElement(element.name(), parent)
        }
    }
}

/** The dispatch could find neither a row nor a composable. */
internal class UnknownLegalElement(
    name: String,
    parent: String?,
) : IllegalArgumentException(
        "No row or composable for the legal-text element $name in ${parent ?: "no parent"}",
    )
