// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.OutlineView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaPressed
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.B
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/**
 * Writes the head of a comparison's outline. It says what the outline lists. A button collapses
 * the outline to a rail of the subdivisions with their counts. Under the head, js/outline.js shows
 * the difference that the reader is at, and updates it as they read. Example: "Difference 663 of
 * 1,828 · Annex IV". The ↑ and ↓ links go to the difference before and after. Both lines stay at
 * the top of the outline as it scrolls. A comparison with no differences has no such line.
 */
@Composable
internal fun OutlineHead(total: Int) {
    Div(attrs = { classes("outline-top") }) {
        P(attrs = { classes("outline-head") }) {
            Span(attrs = { classes("word") }) { Say("outline.label") }
            Span(attrs = { classes("word") }) { Say("outline.differences") }
            val collapse = said("outline.collapse")
            Button(attrs = {
                type(ButtonType.Button)
                classes("outline-rail")
                ariaPressed(false)
                ariaLabel(collapse)
                title(collapse)
            }) { Text("⇤") }
        }
        if (total > 0) {
            P(attrs = {
                classes("outline-follow")
                data("total", total.toString())
            }) {
                Span(attrs = { classes("where") }) { Say(count(total)) }
                val previous = said("differences.previous")
                val next = said("differences.next")
                A(href = "#difference-1", attrs = {
                    classes("move", "up")
                    ariaLabel(previous)
                }) { Text("↑") }
                A(href = "#difference-1", attrs = {
                    classes("move", "down")
                    ariaLabel(next)
                }) { Text("↓") }
            }
        }
    }
}

/**
 * Writes the rail that a comparison's outline collapses to. It shows only while the outline is
 * collapsed. "Outline" is set vertically, then the number of differences, then one link for each
 * subdivision with differences, with its count (one for each section in a one-subdivision
 * comparison). Thus the rail still works as a map. js/outline.js marks the subdivision in view.
 */
@Composable
internal fun OutlineRail(
    outline: OutlineView,
    total: Int,
) {
    Div(attrs = { classes("rail-map") }) {
        Span(attrs = { classes("rail-label") }) { Say("outline.label") }
        Text(" ")
        val title = said(count(total))
        Span(attrs = {
            classes("rail-total")
            title(title)
        }) { Text(total.toString()) }
        for (entry in outline.rail()) {
            Text(" ")
            val stop = said(entry.title())
            A(href = entry.href(), attrs = {
                classes("stop")
                data("first", entry.first().toString())
                title(stop)
            }) {
                Span { Say(entry.label()) }
                B(attrs = { classes("stop-count") }) { Text(entry.count().toString()) }
            }
        }
    }
}

private fun count(total: Int): Message = Message.of("outline.count").with("count", total)
