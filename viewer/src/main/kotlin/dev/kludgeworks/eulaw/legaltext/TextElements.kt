// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext

import androidx.compose.runtime.Composable
import dev.kludgeworks.eulaw.content.AttributeNames.AMENDING_ACT
import dev.kludgeworks.eulaw.content.AttributeNames.END_QUOTE
import dev.kludgeworks.eulaw.content.AttributeNames.HREF
import dev.kludgeworks.eulaw.content.AttributeNames.MARKER
import dev.kludgeworks.eulaw.content.AttributeNames.MODIFICATION
import dev.kludgeworks.eulaw.content.AttributeNames.START_QUOTE
import dev.kludgeworks.eulaw.content.AttributeNames.V
import dev.kludgeworks.eulaw.content.Element
import dev.kludgeworks.eulaw.content.ElementNames.FOOTNOTE_REF
import dev.kludgeworks.eulaw.content.ElementNames.NUMBER
import dev.kludgeworks.eulaw.content.ElementNames.QUOTE
import dev.kludgeworks.eulaw.content.ElementNames.TAG
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Sup
import org.jetbrains.compose.web.dom.TagElement
import org.jetbrains.compose.web.dom.Text

/** The elements of running text that need their own writer. */
internal val textElements: List<OwnElement> =
    listOf(
        OwnElement(NUMBER) { Text(thousands(requireNotNull(it.attribute(V)))) },
        OwnElement(QUOTE) { LegalQuote(it) },
        OwnElement(TAG) { AmendmentTag(it.attribute(AMENDING_ACT), it.attribute(MODIFICATION)) },
        OwnElement(FOOTNOTE_REF) { FootnoteRef(it) },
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
        element.attribute(START_QUOTE)?.let { Text(it) }
        LegalChildren(element)
        element.attribute(END_QUOTE)?.let { Text(it) }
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
        (element.attribute("diff:note-href") ?: element.attribute(HREF))?.let { address("href", it) }
    }) {
        Text("(")
        Sup { element.attribute(MARKER)?.let { Text(it) } }
        Text(")")
    }
}
