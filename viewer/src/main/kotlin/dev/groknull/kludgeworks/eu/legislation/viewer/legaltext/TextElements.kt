// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Sup
import org.jetbrains.compose.web.dom.TagElement
import org.jetbrains.compose.web.dom.Text

/** The elements of running text that need their own writer. */
internal val textElements: List<OwnElement> =
    listOf(
        OwnElement("number") { Text(thousands(requireNotNull(it.attribute("v")))) },
        OwnElement("quote") { LegalQuote(it) },
        OwnElement("tag") { AmendmentTag(it.attribute("amendingAct"), it.attribute("modification")) },
        OwnElement("footnoteRef") { FootnoteRef(it) },
    )

private val whole = Regex("[1-9][0-9]{3,}")
private const val THOUSANDS_GROUP_SIZE = 3

/** Separates groups of thousands in whole numbers with a no-break space. */
internal fun thousands(number: String): String =
    if (whole.matches(number)) {
        number
            .reversed()
            .chunked(THOUSANDS_GROUP_SIZE)
            .joinToString("\u00A0")
            .reversed()
    } else {
        number
    }

@Composable
private fun LegalQuote(element: Element) {
    Span({ classes("quote") }) {
        element.attribute("startQuote")?.let { Text(it) }
        LegalChildren(element)
        element.attribute("endQuote")?.let { Text(it) }
    }
}

/**
 * Writes the control that opens the history of the amended provision. On the page of an act and in
 * a copy, a tag that is not the history control of its provision has no action, so it is not written.
 */
@Composable
internal fun AmendmentTag(
    act: String?,
    modification: String?,
) {
    if (LocalHistoryTag.current != null || LocalOmitSourceIds.current) return
    TagElement<HTMLElement>("text-tag", {
        classes("tag")
        attr("role", "button")
        tabIndex(0)
        act?.let { attr("data-act", it) }
        modification?.let { attr("data-modification", it) }
    }, null)
}

@Composable
private fun FootnoteRef(element: Element) {
    Text(" ")
    A(attrs = {
        classes("footnote-ref")
        element.attribute("diff")?.let { classes("footnote-$it") }
        (element.attribute("diff:note-href") ?: element.attribute("href"))?.let { address("href", it) }
    }) {
        Text("(")
        Sup { element.attribute("marker")?.let { Text(it) } }
        Text(")")
    }
}
