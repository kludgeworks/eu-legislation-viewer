// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dev.kludgeworks.eulaw.content.AttributeNames.AMENDING_ACT
import dev.kludgeworks.eulaw.content.AttributeNames.E_ID
import dev.kludgeworks.eulaw.content.AttributeNames.MODIFICATION
import dev.kludgeworks.eulaw.content.AttributeNames.V
import dev.kludgeworks.eulaw.content.Element
import dev.kludgeworks.eulaw.content.ElementNames.DELETED
import dev.kludgeworks.eulaw.content.ElementNames.HEADING
import dev.kludgeworks.eulaw.content.ElementNames.NUM
import dev.kludgeworks.eulaw.content.ElementNames.OCCURRENCE
import dev.kludgeworks.eulaw.content.ElementNames.P
import dev.kludgeworks.eulaw.content.ElementNames.T
import dev.kludgeworks.eulaw.content.ElementNames.TAG
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** The writers for kept deletions and their footnotes. */
internal val deletionElements: List<OwnElement> =
    listOf(
        OwnElement(DELETED) { KeptDeletion(it) },
        OwnElement("footnotes/deleted") { DeletedFootnotes(it) },
    )

/**
 * Writes a kept deletion. The text of the deletion does not show, so the control of the history of
 * each deleted provision is in the flow of the deletion, beside the name of that provision.
 */
@Composable
private fun KeptDeletion(element: Element) {
    if (element.children().any { it.name() == TAG }) {
        val occurrences = buildList { collectOutermostOccurrences(element, this) }
        val historyTag = LocalHistoryTag.current
        Div({
            classes("deleted")
            if (occurrences.isNotEmpty()) {
                attr("data-deleted", occurrences.joinToString(" ") { it.attribute(E_ID).orEmpty() })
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
                LegalChildren(element) { it.name() == TAG }
            }
        }
    } else {
        Span({ classes("deleted") }) {
            AmendmentTag(element.attribute(AMENDING_ACT), element.attribute(MODIFICATION))
        }
    }
}

/** Names a deleted provision by its number, else by its heading, else by its first paragraph. */
private fun name(occurrence: Element): String =
    listOf(NUM, HEADING, P)
        .firstNotNullOfOrNull { name -> occurrence.children().firstOrNull { it.name() == name } }
        ?.let { words(it) }
        .orEmpty()

private fun words(element: Element): String =
    if (element.name() == T) element.attribute(V).orEmpty() else element.children().joinToString("") { words(it) }

@Composable
private fun DeletedFootnotes(element: Element) {
    Div({ classes("deleted-footnotes") }) {
        LegalChildren(element) { it.name() != TAG }
    }
}

/** Collects occurrences with an eId in text order, stopping at each one. */
private fun collectOutermostOccurrences(
    element: Element,
    occurrences: MutableList<Element>,
) {
    for (child in element.children()) {
        if (child.name() == OCCURRENCE && child.attribute(E_ID) != null) {
            occurrences.add(child)
        } else {
            collectOutermostOccurrences(child, occurrences)
        }
    }
}
