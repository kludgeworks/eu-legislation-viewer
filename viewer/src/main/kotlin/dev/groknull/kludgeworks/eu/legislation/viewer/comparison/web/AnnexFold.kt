// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Swap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxGet
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxSwap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTarget
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul

/** The element under the box that the outline and the annex open in. */
private const val FOLD_TEXT = "next .fold-text"

/**
 * Writes an annex inserted whole as a box that says how many provisions it has, with three ways to
 * see it: its outline, which loads the occurrences of the annex without their text; the annex
 * itself, which loads it from the address of its difference; and the annex on its own in Read, in
 * the version at the To end. The outline and the annex open in place, under the box. The annex is
 * not sent until the reader asks: one annex can be tens of MB.
 */
@Composable
internal fun AnnexFold(
    shown: DifferencesView.Shown,
    page: CompareAddress,
) {
    val eId = shown.difference().eId()
    Div(attrs = { classes("annex-fold") }) {
        P(attrs = { classes("head") }) {
            Span(attrs = { classes("size") }) {
                Say(Message.of("annex.inserted").with("size", shown.size()))
            }
            Text(" · ")
            FoldButton(page.outline(eId), "annex.outline")
            Text(" · ")
            FoldButton(shown.fragment(page), "annex.here")
            Text(" · ")
            A(page.read(eId)) { Say("annex.read") }
        }
        Div(attrs = { classes("fold-text") })
    }
}

/** Writes a button that loads `address` into the element under the box. */
@Composable
private fun FoldButton(
    address: String,
    key: String,
) {
    Button(attrs = {
        type(ButtonType.Button)
        classes("link")
        hxGet(address)
        hxTarget(FOLD_TEXT)
        hxSwap(Swap.InnerHtml)
    }) { Say(key) }
}

/**
 * Writes the outline of an annex inserted whole: its occurrences, without their text, each with a
 * link to its place in Read in the version at the To end. An occurrence with no eId has no link. An
 * outline with no entries says so.
 */
@Composable
internal fun AnnexOutline(
    entries: List<Outline.Entry>,
    page: CompareAddress,
) {
    if (entries.isEmpty()) {
        P(attrs = { classes("status") }) { Say("annex.outline.none") }
        return
    }
    AnnexEntries(entries, page)
}

@Composable
private fun AnnexEntries(
    entries: List<Outline.Entry>,
    page: CompareAddress,
) {
    Ul(attrs = { classes("annex-outline") }) {
        for (entry in entries) {
            Li {
                val label = "${entry.num()} ${entry.heading()}".trim().ifEmpty { entry.kind() }
                if (entry.eId().isEmpty()) {
                    Text(label)
                } else {
                    A(page.read(entry.eId())) { Text(label) }
                }
                if (entry.entries().isNotEmpty()) {
                    AnnexEntries(entry.entries(), page)
                }
            }
        }
    }
}
