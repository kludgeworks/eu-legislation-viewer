// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AmendingPage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Details
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Summary
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Swap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.U
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxGet
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxSwap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTarget
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTrigger
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul

@Composable
internal fun ChangeSequence(
    sequence: AmendingPage.Sequence,
    open: Boolean,
) {
    Section(attrs = { attr("class", "change-sequence ${sequence.tone().orEmpty()}") }) {
        val statement = sequence.statement()
        if (statement != null) {
            P(attrs = { classes("statement") }) {
                Say(statement)
                Text(" ")
                Span(attrs = { classes("size") }) {
                    Say(Message.of("provisions.count").with("count", sequence.changes().size))
                }
            }
        }
        Ul({
            classes("changes")
            if (sequence.worded()) data("worded", "true")
        }) {
            for (change in sequence.changes()) {
                Li({
                    classes("change")
                    id(change.anchor())
                }) {
                    val wording = change.wording()
                    if (wording == null) ChangeName(change) else ChangeWording(change, wording, open)
                }
            }
        }
    }
}

@Composable
private fun ChangeName(change: AmendingPage.Change) {
    Span(attrs = { classes("place") }) { Text(change.place()) }
    Text(" ")
    Span(attrs = { classes("made") }) { Say(change.made()) }
}

@Composable
private fun ChangeWording(
    change: AmendingPage.Change,
    wording: String,
    open: Boolean,
) {
    Details({
        classes("wording")
        if (open) attr("open", "")
        hxGet(wording)
        hxTrigger(if (open) "load" else "toggle once")
        hxTarget("find .wording-text")
        hxSwap(Swap.InnerHtml)
    }) {
        Summary({ classes("name") }) {
            ChangeName(change)
            Span(attrs = { classes("show") }) {
                Text(" · ")
                U({ classes("word") }) { Say("amending.wording") }
            }
        }
        Div(attrs = { classes("wording-text") }) {
            P(attrs = { classes("hint") }) { Say("fold.loading") }
        }
    }
}
