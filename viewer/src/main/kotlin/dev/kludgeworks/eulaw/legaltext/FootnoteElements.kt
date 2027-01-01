// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext

import androidx.compose.runtime.Composable
import dev.kludgeworks.eulaw.content.AttributeName
import dev.kludgeworks.eulaw.content.Element
import dev.kludgeworks.eulaw.content.MarkAttribute
import dev.kludgeworks.eulaw.content.MarkChoice
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

@Composable
internal fun Footnote(element: Element) {
    val anchor = element.attribute(MarkAttribute.NOTE_ID) ?: occurrenceId(element)
    Div({
        classes("footnote")
        element.written(MarkChoice.ONLY)?.let { classes("footnote-${it.value()}") }
        anchor?.let { id(it) }
    }) {
        Span({ classes("footnote-marker") }) { Text("(${element.attribute(AttributeName.MARKER).orEmpty()})") }
        LegalChildren(element)
    }
}
