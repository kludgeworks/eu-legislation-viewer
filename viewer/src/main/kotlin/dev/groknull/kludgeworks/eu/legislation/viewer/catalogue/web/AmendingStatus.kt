// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AmendingPage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaHidden
import org.jetbrains.compose.web.attributes.ARel
import org.jetbrains.compose.web.attributes.rel
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.B
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import java.time.LocalDate

@Composable
internal fun AmendingStatus(
    day: LocalDate,
    state: List<Message>,
    clause: AmendingPage.Clause?,
) {
    P(attrs = { classes("amending-status") }) {
        B { Say(Message.of("history.on").with("day", day)) }
        for (sentence in state) {
            Text(" ")
            Say(sentence)
        }
        if (clause != null) {
            Text(" ")
            A(href = clause.href(), attrs = { rel(ARel.External) }) {
                Say(clause.label())
                Span(attrs = { ariaHidden() }) { Text(" ↗") }
                Span(attrs = { classes("opens") }) {
                    Text(" ")
                    Say("journal.opens")
                }
            }
        }
    }
}
