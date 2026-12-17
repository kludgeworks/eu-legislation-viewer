// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.P

@Composable
internal fun Looking(line: Message) {
    Div(attrs = { classes("looking") }) {
        P(attrs = { classes("line") }) { Say(line) }
        P(attrs = { classes("slow") }) { Say("lookup.slow") }
    }
}
