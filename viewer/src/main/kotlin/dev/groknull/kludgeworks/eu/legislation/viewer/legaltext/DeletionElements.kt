// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span

/** The writers for kept deletions and their footnotes. */
internal val deletionElements: List<OwnElement> =
    listOf(
        OwnElement("deleted") { KeptDeletion(it) },
        OwnElement("footnotes/deleted") { DeletedFootnotes(it) },
    )

/**
 * Writes a kept deletion. The control of the history of each deleted provision is at the deletion:
 * a live provision can have the same eId as an occurrence in it.
 */
@Composable
private fun KeptDeletion(element: Element) {
    if (element.children().any { it.name() == "tag" }) {
        val eIds = buildList { collectOutermostOccurrenceIds(element, this) }
        val historyTag = LocalHistoryTag.current
        Div({
            classes("deleted")
            if (eIds.isNotEmpty()) attr("data-deleted", eIds.joinToString(" "))
        }) {
            eIds.forEach { eId -> historyTag?.invoke("deleted/$eId")?.invoke() }
            CompositionLocalProvider(LocalHistoryTag provides historyTag?.let { { _: String -> null } }) {
                LegalChildren(element) { it.name() == "tag" }
            }
        }
    } else {
        Span({ classes("deleted") }) {
            AmendmentTag(element.attribute("amendingAct"), element.attribute("modification"))
        }
    }
}

@Composable
private fun DeletedFootnotes(element: Element) {
    Div({ classes("deleted-footnotes") }) {
        LegalChildren(element) { it.name() != "tag" }
    }
}

/** Collects occurrence eIds in text order, stopping at an occurrence with an eId. */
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
