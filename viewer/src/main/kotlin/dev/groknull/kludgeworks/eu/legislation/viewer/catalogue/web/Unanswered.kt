// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.Unanswered
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaHidden
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabelledBy
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import org.jetbrains.compose.web.attributes.ARel
import org.jetbrains.compose.web.attributes.rel
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

@Composable
internal fun Unanswered(unanswered: Unanswered) {
    Section(
        attrs = {
            classes("failure-panel", "fault")
            role("alert")
            ariaLabelledBy("lookup-failed")
        },
    ) {
        Div(attrs = { classes("top") }) {
            H2(attrs = {
                id("lookup-failed")
                classes("what")
            }) { Say("lookup.unanswered.heading") }
            P(attrs = { classes("meaning") }) { Say("lookup.unanswered.words") }
        }
        Div(attrs = { classes("choices") }) {
            A(href = unanswered.again(), attrs = { classes("button") }) { Say("failure.retry") }
            Text(" ")
            A(href = unanswered.eurLex(), attrs = { rel(ARel.External) }) {
                Say("failure.action.eurLex")
                Span(attrs = { ariaHidden() }) { Text(" ↗") }
                Span(attrs = { classes("visually-hidden") }) {
                    Text(" ")
                    Say("journal.opens")
                }
            }
        }
    }
}
