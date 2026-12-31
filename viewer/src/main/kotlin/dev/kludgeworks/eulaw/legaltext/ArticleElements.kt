// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext

import androidx.compose.runtime.Composable
import dev.kludgeworks.eulaw.content.AttributeNames.XML_LANG
import dev.kludgeworks.eulaw.content.Element
import dev.kludgeworks.eulaw.content.ElementNames.LEGAL_TEXT
import org.jetbrains.compose.web.dom.Article
import org.jetbrains.compose.web.dom.Header
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** The writer for a whole legal text. */
internal val articleElements: List<OwnElement> = listOf(OwnElement(LEGAL_TEXT) { LegalArticle(it) })

@Composable
private fun LegalArticle(element: Element) {
    Article({
        classes("legal-text", "legal-text-${element.attribute("kind").orEmpty()}")
        element.attribute(XML_LANG)?.let { attr("lang", it) }
    }) {
        JournalHeader.of(element)?.let { OfficialJournalHeader(it) }
        LegalChildren(element)
    }
}

@Composable
private fun OfficialJournalHeader(header: JournalHeader) {
    Header({ classes("journal-header") }) {
        Span({ classes("journal-date") }) { Text(header.date()) }
        Span({ classes("journal-language") }) { Text(header.language()) }
        Span({ classes("journal-name") }) { Text(header.journal()) }
        Span({ classes("journal-reference") }) { Text(header.reference()) }
    }
    // Keep the newline after the header in the legal text.
    Text("\n")
}
