// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext

import androidx.compose.runtime.Composable
import dev.kludgeworks.eulaw.content.AttributeName
import dev.kludgeworks.eulaw.content.AttributeName.BOX
import dev.kludgeworks.eulaw.content.AttributeName.DEPTH
import dev.kludgeworks.eulaw.content.AttributeName.NUMBERED
import dev.kludgeworks.eulaw.content.AttributeName.RANK
import dev.kludgeworks.eulaw.content.AttributeName.SEPARATOR
import dev.kludgeworks.eulaw.content.Element
import dev.kludgeworks.eulaw.content.ElementName.HEADING
import dev.kludgeworks.eulaw.content.ElementName.NUM
import dev.kludgeworks.eulaw.content.ElementName.OCCURRENCE
import dev.kludgeworks.eulaw.content.ElementName.TAG
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.TagElement
import org.jetbrains.compose.web.dom.Text

private val runInNames = setOf(NUM, HEADING)
private const val MAX_HEADING_LEVEL = 6

@Composable
internal fun Occurrence(element: Element) {
    val rank = element.attribute(RANK)
    val numbered = element.attribute(NUMBERED) == "true"
    val runIn = numbered && element.children().any { it.name() == HEADING }
    val titled = rank != null || runIn
    val occurrenceId = occurrenceId(element)
    Div({
        occurrenceAttributes(element, numbered && !titled, occurrenceId)
        element.attribute(BOX)?.let { attr("data-box", it) }
    }) {
        ChangeSign(element)
        HistoryControl(occurrenceId)
        if (titled) {
            LegalChildren(element) { it.name() == TAG }
            Title(element, rank, runIn)
            val names = if (runIn) runInNames else Element.TITLES
            LegalChildren(element) { it.name() != TAG && it.name() !in names }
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
            LegalChildren(element) { it.name() in Element.TITLES }
        }
    }
    Text("\n")
}

@Composable
internal fun LegalList(element: Element) {
    val separator = element.attribute(SEPARATOR)
    Div({ classes("list", "list-${element.attribute(AttributeName.KIND).orEmpty()}") }) {
        if (separator == null) {
            LegalChildren(element)
        } else {
            for (child in element.children()) {
                if (child.name() == OCCURRENCE) {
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
    Div({ occurrenceAttributes(element, element.attribute(NUMBERED) == "true", occurrenceId) }) {
        ChangeSign(element)
        HistoryControl(occurrenceId)
        LegalChildren(element) { it.name() == TAG }
        NumberAndHeading(element)
        Text(" ")
        Span({ classes("separator") }) { Text(separator) }
        Text(" ")
        LegalChildren(element) { it.name() != TAG && it.name() !in runInNames }
    }
    Text("\n")
}

@Composable
private fun NumberAndHeading(element: Element) {
    LegalChildren(element) { it.name() == NUM }
    Text(" ")
    LegalChildren(element) { it.name() == HEADING }
}

private fun AttrsScope<*>.occurrenceAttributes(
    element: Element,
    numbered: Boolean,
    occurrenceId: String?,
) {
    classes("occurrence", "occurrence-${element.attribute(AttributeName.KIND).orEmpty()}")
    if (numbered) classes("numbered")
    occurrenceId?.let { id(it) }
    changeAttributes(element)
    element.attribute(DEPTH)?.let { attr("data-depth", it) }
}
