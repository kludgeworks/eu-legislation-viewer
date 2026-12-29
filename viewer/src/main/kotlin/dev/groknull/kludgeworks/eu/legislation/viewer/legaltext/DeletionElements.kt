// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** The writers for kept deletions and their footnotes. */
internal val deletionElements: List<OwnElement> =
    listOf(
        OwnElement("deleted") { KeptDeletion(it) },
        OwnElement("footnotes/deleted") { DeletedFootnotes(it) },
    )

/**
 * Writes a kept deletion. The text of the deletion does not show, so the control of the history of
 * each deleted provision is in the flow of the deletion, beside the name of that provision.
 */
@Composable
private fun KeptDeletion(element: Element) {
    if (element.children().any { it.name() == "tag" }) {
        val occurrences = buildList { collectOutermostOccurrences(element, this) }
        val historyTag = LocalHistoryTag.current
        Div({
            classes("deleted")
            if (occurrences.isNotEmpty()) {
                attr("data-deleted", occurrences.joinToString(" ") { it.attribute("eId").orEmpty() })
            }
        }) {
            CompositionLocalProvider(LocalHistoryTag provides historyTag?.let { { _: String -> null } }) {
                occurrences.forEach { occurrence ->
                    historyTag?.invoke("deleted/${occurrence.attribute("eId")}")?.let { control ->
                        Span({ classes("deleted-provision") }) {
                            control()
                            Span({ classes("deleted-name") }) { Text(name(occurrence)) }
                        }
                    }
                }
                LegalChildren(element) { it.name() == "tag" }
            }
        }
    } else {
        Span({ classes("deleted") }) {
            AmendmentTag(element.attribute("amendingAct"), element.attribute("modification"))
        }
    }
}

/** Names a deleted provision by its number, else by its heading, else by its first paragraph. */
private fun name(occurrence: Element): String =
    listOf("num", "heading", "p")
        .firstNotNullOfOrNull { name -> occurrence.children().firstOrNull { it.name() == name } }
        ?.let { words(it) }
        .orEmpty()

private fun words(element: Element): String =
    if (element.name() == "t") element.attribute("v").orEmpty() else element.children().joinToString("") { words(it) }

@Composable
private fun DeletedFootnotes(element: Element) {
    Div({ classes("deleted-footnotes") }) {
        LegalChildren(element) { it.name() != "tag" }
    }
}

/** Collects occurrences with an eId in text order, stopping at each one. */
private fun collectOutermostOccurrences(
    element: Element,
    occurrences: MutableList<Element>,
) {
    for (child in element.children()) {
        if (child.name() == "occurrence" && child.attribute("eId") != null) {
            occurrences.add(child)
        } else {
            collectOutermostOccurrences(child, occurrences)
        }
    }
}
