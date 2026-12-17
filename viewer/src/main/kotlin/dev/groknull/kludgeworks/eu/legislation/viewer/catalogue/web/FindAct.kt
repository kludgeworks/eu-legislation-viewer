// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Label
import org.jetbrains.compose.web.dom.P

@Composable
internal fun FindAct(
    typed: String,
    examples: Message,
) {
    val hint = said("site.find.hint")
    Form(
        attrs = {
            classes("find-act")
            attr("method", "get")
            attr("action", "/")
            role("search")
        },
    ) {
        Label(forId = "q", attrs = { classes("label") }) { Say("site.find.label") }
        Div(attrs = { classes("field") }) {
            Input(InputType.Search) {
                classes("box")
                id("q")
                attr("name", "q")
                attr("value", typed)
                attr("placeholder", hint)
                if (typed.isEmpty()) attr("autofocus", "")
            }
            Button(attrs = {
                classes("go")
                type(ButtonType.Submit)
            }) { Say("home.find.go") }
        }
        P(attrs = { classes("examples") }) { Say(examples) }
    }
}
