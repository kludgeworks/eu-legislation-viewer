// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import org.jetbrains.compose.web.attributes.AttrsScope
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Sup
import org.jetbrains.compose.web.dom.Text

/** The footnotes and the references to them. */
internal val footnoteElements: List<OwnElement> =
    listOf(
        Ported("footnote") { Footnote(it) },
        Ported("footnoteRef") { FootnoteRef(it) },
    )

/** Writes a footnote with its parenthesized marker and body. */
@Composable
internal fun Footnote(element: Element) {
    val anchor = element.attribute("diff:note-id") ?: occurrenceId(element)
    Div({
        classes("footnote")
        footnoteDiffClass(element)
        anchor?.let { id(it) }
    }) {
        Span({ classes("footnote-marker") }) { Text("(${element.attribute("marker").orEmpty()})") }
        LegalChildren(element)
    }
}

/** Writes the leading space and the link whose marker alone is raised. */
@Composable
internal fun FootnoteRef(element: Element) {
    Text(" ")
    A(attrs = {
        classes("footnote-ref")
        footnoteDiffClass(element)
        (element.attribute("diff:note-href") ?: element.attribute("href"))?.let { attr("href", legalAddress(it)) }
    }) {
        Text("(")
        Sup { element.attribute("marker")?.let { Text(it) } }
        Text(")")
    }
}

/** Adds the comparison class for a footnote or reference with a diff attribute. */
private fun AttrsScope<*>.footnoteDiffClass(element: Element) {
    element.attribute("diff")?.let { legalClasses("footnote-$it") }
}
