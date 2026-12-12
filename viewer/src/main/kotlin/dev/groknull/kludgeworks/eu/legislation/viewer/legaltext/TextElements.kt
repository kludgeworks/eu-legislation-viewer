// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.Article
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Header
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.TagElement
import org.jetbrains.compose.web.dom.Text

/** The text, its lists, numbers, quotes, figures, images and tags. */
internal val textElements: List<OwnElement> =
    listOf(
        Ported("legalText") { LegalArticle(it) },
        Ported("list") { LegalList(it) },
        Ported("number") { LegalNumber(it) },
        Ported("quote") { LegalQuote(it) },
        Ported("figure") { LegalFigure(it) },
        Ported("img") { LegalImage(it) },
        Ported("tag") { AmendmentTag(TextTag(it.attribute("amendingAct"), it.attribute("modification"))) },
    )

/** Writes the text with its Official Journal header, when one is available. */
@Composable
internal fun LegalArticle(element: Element) {
    val kind = element.attribute("kind").orEmpty()
    Article({
        classes("legal-text")
        legalClasses("legal-text-$kind")
        element.attribute("xml:lang")?.let { attr("lang", it) }
    }) {
        JournalHeader.of(element)?.let { OfficialJournalHeader(it) }
        LegalChildren(element)
    }
}

/** Writes the date, language, journal name and reference of the published act. */
@Composable
internal fun OfficialJournalHeader(header: JournalHeader) {
    Header({ classes("journal-header") }) {
        Span({ classes("journal-date") }) { Text(header.date()) }
        Span({ classes("journal-language") }) { Text(header.language()) }
        Span({ classes("journal-name") }) { Text(header.journal()) }
        Span({ classes("journal-reference") }) { Text(header.reference()) }
    }
    // A newline ends it, in the HTML that the tests expect.
    Text("\n")
}

/** Writes a list, with its own treatment of definition entries if it gives a separator. */
@Composable
internal fun LegalList(element: Element) {
    val kind = element.attribute("kind").orEmpty()
    val separator = element.attribute("separator")
    Div({
        classes("list")
        legalClasses("list-$kind")
    }) {
        if (separator == null) {
            LegalChildren(element)
        } else {
            for (child in element.children()) {
                if (child.name() == "occurrence") {
                    EarlierContent(child) { Definition(child, separator) }
                } else {
                    LegalText(child)
                }
            }
        }
    }
}

/** Children rendered before the definition's body. */
private val definitionPrefix = setOf("tag", "num", "heading")

/** Writes a definition entry with the list's separator between the term and its definition. */
@Composable
internal fun Definition(
    element: Element,
    separator: String,
) {
    val kind = element.attribute("kind").orEmpty()
    val occurrenceId = occurrenceId(element)
    Div({
        classes("occurrence")
        legalClasses("occurrence-$kind")
        if (element.attribute("numbered") == "true") classes("numbered")
        occurrenceId?.let { id(it) }
        changeAttributes(element)
        element.attribute("depth")?.let { data("depth", it) }
    }) {
        ChangeSign(element)
        LegalChildren(element) { it.name() == "tag" }
        LegalChildren(element) { it.name() == "num" }
        Text(" ")
        LegalChildren(element) { it.name() == "heading" }
        Text(" ")
        Span({ classes("separator") }) { Text(separator) }
        Text(" ")
        LegalChildren(element) { it.name() !in definitionPrefix }
    }
    // A newline ends it, in the HTML that the tests expect.
    Text("\n")
}

/** Writes the number as running text, grouping its thousands when appropriate. */
@Composable
internal fun LegalNumber(element: Element) {
    Text(thousands(requireNotNull(element.attribute("v"))))
}

/** A positive whole number of at least four ASCII digits, with no leading zero. */
private val whole = Regex("[1-9][0-9]{3,}")

/** The number of digits in each full group of a whole number. */
private const val THOUSANDS_GROUP_SIZE = 3

/** Separates thousands with a no-break space and leaves other numbers as written. */
private fun thousands(number: String): String =
    if (whole.matches(number)) {
        number
            .reversed()
            .chunked(THOUSANDS_GROUP_SIZE)
            .joinToString("\u00A0")
            .reversed()
    } else {
        number
    }

/** Writes quoted children between the marks supplied by the source. */
@Composable
internal fun LegalQuote(element: Element) {
    Span({ classes("quote") }) {
        element.attribute("startQuote")?.let { Text(it) }
        LegalChildren(element)
        element.attribute("endQuote")?.let { Text(it) }
    }
}

/** The amendment fields used by the text-tag custom element. */
internal data class TextTag(
    val amendingAct: String?,
    val modification: String?,
)

/** Writes the text-tag control that opens the history of the amended provision. */
@Composable
internal fun AmendmentTag(tag: TextTag) {
    val standalone = LocalHistoryTag.current == null && !LocalOmitSourceIds.current
    TagElement<HTMLElement>("text-tag", {
        classes("tag")
        if (standalone) {
            role("button")
            tabIndex(0)
        }
        tag.amendingAct?.let { data("act", it) }
        tag.modification?.let { data("modification", it) }
    }) {}
}
