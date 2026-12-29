// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.TagElement
import org.jetbrains.compose.web.dom.Text

/** The writers for occurrences and lists. */
internal val occurrenceElements: List<OwnElement> =
    listOf(
        OwnElement("occurrence") { Occurrence(it) },
        OwnElement("list") { LegalList(it) },
    )

private val titleNames = setOf("num", "heading", "subheading")
private val runInNames = setOf("num", "heading")
private const val MAX_HEADING_LEVEL = 6

@Composable
private fun Occurrence(element: Element) {
    val rank = element.attribute("rank")
    val numbered = element.attribute("numbered") == "true"
    val runIn = numbered && element.children().any { it.name() == "heading" }
    val titled = rank != null || runIn
    val occurrenceId = occurrenceId(element)
    Div({
        occurrenceAttributes(element, numbered && !titled, occurrenceId)
        element.attribute("box")?.let { attr("data-box", it) }
    }) {
        ChangeSign(element)
        HistoryControl(occurrenceId)
        if (titled) {
            LegalChildren(element) { it.name() == "tag" }
            Title(element, rank, runIn)
            val names = if (runIn) runInNames else titleNames
            LegalChildren(element) { it.name() != "tag" && it.name() !in names }
        } else {
            LegalChildren(element)
        }
    }
}

/**
 * Writes the control that opens the history of the occurrence, at the level of the occurrence and
 * not in a paragraph, whatever level its tags are at.
 */
@Composable
private fun HistoryControl(occurrenceId: String?) {
    occurrenceId?.let { LocalHistoryTag.current?.invoke(it) }?.invoke()
}

@Composable
private fun Title(
    element: Element,
    rank: String?,
    runIn: Boolean,
) {
    val level = rank?.let { (it.toInt() + 1).coerceAtMost(MAX_HEADING_LEVEL) }
    val tag = if (level != null && level > 1) "h$level" else "div"
    TagElement<HTMLElement>(tag, {
        classes("title")
        if (runIn) classes("title-run-in")
    }) {
        if (runIn) {
            NumberAndHeading(element)
        } else {
            LegalChildren(element) { it.name() in titleNames }
        }
    }
    Text("\n")
}

@Composable
private fun LegalList(element: Element) {
    val separator = element.attribute("separator")
    Div({ classes("list", "list-${element.attribute("kind").orEmpty()}") }) {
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

@Composable
private fun Definition(
    element: Element,
    separator: String,
) {
    val occurrenceId = occurrenceId(element)
    Div({ occurrenceAttributes(element, element.attribute("numbered") == "true", occurrenceId) }) {
        ChangeSign(element)
        HistoryControl(occurrenceId)
        LegalChildren(element) { it.name() == "tag" }
        NumberAndHeading(element)
        Text(" ")
        Span({ classes("separator") }) { Text(separator) }
        Text(" ")
        LegalChildren(element) { it.name() != "tag" && it.name() !in runInNames }
    }
    Text("\n")
}

@Composable
private fun NumberAndHeading(element: Element) {
    LegalChildren(element) { it.name() == "num" }
    Text(" ")
    LegalChildren(element) { it.name() == "heading" }
}

private fun AttrsScope<*>.occurrenceAttributes(
    element: Element,
    numbered: Boolean,
    occurrenceId: String?,
) {
    classes("occurrence", "occurrence-${element.attribute("kind").orEmpty()}")
    if (numbered) classes("numbered")
    occurrenceId?.let { id(it) }
    changeAttributes(element)
    element.attribute("depth")?.let { attr("data-depth", it) }
}
