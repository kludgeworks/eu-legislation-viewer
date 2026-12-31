// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext

import androidx.compose.runtime.Composable
import dev.kludgeworks.eulaw.content.AttributeName.END_QUOTE
import dev.kludgeworks.eulaw.content.AttributeName.HREF
import dev.kludgeworks.eulaw.content.AttributeName.MARKER
import dev.kludgeworks.eulaw.content.AttributeName.START_QUOTE
import dev.kludgeworks.eulaw.content.AttributeName.V
import dev.kludgeworks.eulaw.content.Element
import dev.kludgeworks.eulaw.content.MarkAttribute
import dev.kludgeworks.eulaw.content.MarkChoice
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Sup
import org.jetbrains.compose.web.dom.TagElement
import org.jetbrains.compose.web.dom.Text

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
internal fun LegalNumber(element: Element) {
    Text(thousands(requireNotNull(element.attribute(V))))
}

@Composable
internal fun LegalQuote(element: Element) {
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
internal fun FootnoteRef(element: Element) {
    Text(" ")
    A(attrs = {
        classes("footnote-ref")
        element.written(MarkChoice.ONLY)?.let { classes("footnote-${it.value()}") }
        (element.attribute(MarkAttribute.NOTE_HREF) ?: element.attribute(HREF))?.let { address("href", it) }
    }) {
        Text("(")
        Sup { element.attribute(MARKER)?.let { Text(it) } }
        Text(")")
    }
}
