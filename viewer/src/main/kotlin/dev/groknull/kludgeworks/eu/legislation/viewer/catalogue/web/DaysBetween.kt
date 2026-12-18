// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.B
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text
import java.time.LocalDate

@Composable
internal fun DaysBetween(
    first: LocalDate,
    day: LocalDate,
    said: Message,
    compare: String?,
) {
    Div(attrs = { classes("days-between") }) {
        P(attrs = { classes("said") }) {
            B { Say(Message.of("history.between.days").with("first", first).with("day", day)) }
            Text(" ")
            Say(said)
        }
        if (compare != null) {
            A(
                href = compare,
                attrs = {
                    classes("button")
                    data("view", "differences")
                },
            ) { Say("history.between.compare") }
        }
    }
}
