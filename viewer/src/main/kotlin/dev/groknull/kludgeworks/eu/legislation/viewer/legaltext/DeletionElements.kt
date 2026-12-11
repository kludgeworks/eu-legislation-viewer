// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.TagElement

/** The deletions and deleted footnotes that an ordinary text keeps. */
internal val deletionElements: List<OwnElement> =
    listOf(
        Ported("deleted") { KeptDeletion(it) },
        Ported("footnotes/deleted") { DeletedFootnotes(it) },
    )

/** Writes only the amendment marker for a kept deletion. */
@Composable
internal fun KeptDeletion(element: Element) {
    if (element.children().any { it.name() == "tag" }) {
        val eIds = deletedOccurrences(element)
        Div({
            classes("deleted")
            if (eIds.isNotEmpty()) attr("data-deleted", eIds)
        }) {
            LegalChildren(element) { it.name() == "tag" }
        }
    } else {
        Span({ classes("deleted") }) {
            DeletionMarker(element.attribute("amendingAct"), element.attribute("modification"))
        }
    }
}

/** Writes the inline marker using the amendment attributes of the deletion itself. */
@Composable
private fun DeletionMarker(
    act: String?,
    modification: String?,
) {
    TagElement<HTMLElement>("text-tag", {
        classes("tag")
        attr("role", "button")
        attr("tabindex", "0")
        act?.let { attr("data-act", it) }
        modification?.let { attr("data-modification", it) }
    }, null)
}

/** Keeps deleted footnotes available to their references and omits their amendment tags. */
@Composable
internal fun DeletedFootnotes(element: Element) {
    Div({ classes("deleted-footnotes") }) {
        LegalChildren(element) { it.name() != "tag" }
    }
}

/** Formats the first occurrence eIds on each branch in source order for the history marker. */
private fun deletedOccurrences(deletion: Element): String {
    val eIds = buildList { collectOutermostOccurrenceIds(deletion, this) }
    return eIds.joinToString(" ")
}

/** Collects occurrence eIds, stopping at an occurrence with an eId. */
private fun collectOutermostOccurrenceIds(
    element: Element,
    eIds: MutableList<String>,
) {
    for (child in element.children()) {
        val eId = if (child.name() == "occurrence") child.attribute("eId") else null
        if (eId == null) {
            collectOutermostOccurrenceIds(child, eIds)
        } else {
            eIds.add(eId)
        }
    }
}
