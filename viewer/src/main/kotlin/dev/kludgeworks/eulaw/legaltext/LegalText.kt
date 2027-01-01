// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext

import androidx.compose.runtime.Composable
import dev.kludgeworks.eulaw.content.AttributeName.E_ID
import dev.kludgeworks.eulaw.content.Element
import dev.kludgeworks.eulaw.content.ElementName.LONG_TITLE
import dev.kludgeworks.eulaw.content.ElementName.OCCURRENCE
import dev.kludgeworks.eulaw.content.ElementName.PREFACE
import dev.kludgeworks.eulaw.content.ElementName.TAG
import dev.kludgeworks.eulaw.content.Name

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
    val provision = if (parent == PREFACE || parent == LONG_TITLE) Provision.Title else null
    val firstTag = element.children().firstOrNull { it.name() == TAG }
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
    parent: Name?,
    asItself: Boolean = false,
) {
    val eId = if (asItself || element.name() != OCCURRENCE) null else element.attribute(E_ID)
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
    name: Name,
    parent: Name?,
) : IllegalArgumentException(
        "No row or composable for the legal-text element $name in ${parent ?: "no parent"}",
    )
