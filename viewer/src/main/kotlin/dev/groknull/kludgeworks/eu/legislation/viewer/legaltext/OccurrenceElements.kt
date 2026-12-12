// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.AttrBuilderContext
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.TagElement
import org.jetbrains.compose.web.dom.Text

/** The occurrences, each with its title. */
internal val occurrenceElements: List<OwnElement> =
    listOf(
        Ported("occurrence") { Occurrence(it) },
    )

/** The title children of an occurrence. A run-in title leaves the subheading in the body. */
private val titleNames = setOf("num", "heading", "subheading")

/** The children moved ahead of the body when the title runs in. */
private val runInPreludeNames = setOf("tag", "num", "heading")

/** Writes the occurrence itself, including any title. */
@Composable
internal fun Occurrence(element: Element) {
    val rank = element.attribute("rank")
    val numbered = element.attribute("numbered") == "true"
    val runIn = numbered && element.children().any { it.name() == "heading" }
    val titled = rank != null || runIn
    val kind = element.attribute("kind").orEmpty()

    val occurrenceId = occurrenceId(element)
    Div({
        classes("occurrence")
        legalClasses("occurrence-$kind")
        if (numbered && !titled) classes("numbered")
        occurrenceId?.let { id(it) }
        changeAttributes(element)
        element.attribute("depth")?.let { attr("data-depth", it) }
        element.attribute("box")?.let { attr("data-box", it) }
    }) {
        ChangeSign(element)
        if (titled) {
            LegalChildren(element) { it.name() == "tag" }
            val tag = titleTag(rank)
            if (runIn) {
                Title(tag, attrs = { classes("title-run-in") }) {
                    LegalChildren(element) { it.name() == "num" }
                    Text(" ")
                    LegalChildren(element) { it.name() == "heading" }
                }
                LegalChildren(element) { it.name() !in runInPreludeNames }
            } else {
                Title(tag) { LegalChildren(element) { it.name() in titleNames } }
                LegalChildren(element) { it.name() != "tag" && it.name() !in titleNames }
            }
        } else {
            LegalChildren(element)
        }
    }
}

/** Writes an occurrence title in the HTML element selected for its rank, followed by a newline. */
@Composable
private fun Title(
    tag: String,
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
) {
    TagElement<HTMLElement>(tag, {
        classes("title")
        attrs?.invoke(this)
    }) { content() }
    // A line break follows every heading, in the HTML that the tests expect.
    Text("\n")
}

/** The deepest heading level in HTML. */
private const val MAX_HEADING_LEVEL = 6

/** Maps an outline rank to an HTML heading, with the long title occupying h1. */
private fun titleTag(rank: String?): String {
    val level = rank?.let { (it.toInt() + 1).coerceAtMost(MAX_HEADING_LEVEL) }
    return if (level != null && level > 1) "h$level" else "div"
}
