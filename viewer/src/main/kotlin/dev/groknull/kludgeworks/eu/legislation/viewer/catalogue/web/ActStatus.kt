// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.B
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text
import java.time.LocalDate

@Composable
internal fun ActStatus(
    day: LocalDate,
    state: List<Message>,
    read: String,
) {
    P(attrs = { classes("act-status") }) {
        B { Say(Message.of("history.on").with("day", day)) }
        Text(" ")
        for (sentence in state) {
            Say(sentence)
            Text(" ")
        }
        A(href = read, attrs = { data("view", "read") }) { Say("history.read") }
    }
}
