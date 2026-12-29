// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** The writer for footnotes. */
internal val footnoteElements: List<OwnElement> = listOf(OwnElement("footnote") { Footnote(it) })

@Composable
private fun Footnote(element: Element) {
    val anchor = element.attribute("diff:note-id") ?: occurrenceId(element)
    Div({
        classes("footnote")
        element.attribute("diff")?.let { classes("footnote-$it") }
        anchor?.let { id(it) }
    }) {
        Span({ classes("footnote-marker") }) { Text("(${element.attribute("marker").orEmpty()})") }
        LegalChildren(element)
    }
}
