// SPDX-License-Identifier: MIT
@file:JvmName("Outline")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline.Entry
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Details
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Summary
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul

@Composable
internal fun Outline(
    entries: List<Entry>,
    open: Boolean,
) {
    Ul(attrs = { classes("entries") }) {
        for (entry in entries) {
            val name = "${entry.num()} ${entry.heading()}".trim { Character.isWhitespace(it) }.ifEmpty { entry.kind() }
            val branch = entry.entries().isNotEmpty()
            Li(attrs = {
                classes("entry")
                if (branch) classes("branch")
            }) {
                A(attrs = {
                    classes("goto")
                    if (entry.eId().isNotEmpty()) attr("href", "#${entry.eId()}")
                }) { Text(name) }
                if (branch) {
                    Details(attrs = {
                        classes("subdivisions")
                        if (open) attr("open", "")
                    }) {
                        Summary(attrs = { classes("toggle") }) {
                            Span(attrs = { classes("visually-hidden") }) {
                                Say(Message.of("outline.subdivisions").with("name", name))
                            }
                        }
                        Outline(entry.entries(), open = false)
                    }
                }
            }
        }
    }
}
