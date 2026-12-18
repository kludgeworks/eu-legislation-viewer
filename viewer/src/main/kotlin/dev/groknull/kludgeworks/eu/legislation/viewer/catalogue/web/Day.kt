// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.DayView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.DayPicker
import dev.groknull.kludgeworks.eu.legislation.viewer.site.LocalWords
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxPreserve
import org.jetbrains.compose.web.attributes.FormMethod
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.action
import org.jetbrains.compose.web.attributes.method
import org.jetbrains.compose.web.attributes.name
import org.jetbrains.compose.web.attributes.required
import org.jetbrains.compose.web.attributes.value
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Label
import org.jetbrains.compose.web.dom.Text

/** Writes the day control and its form for use without scripts. */
@Composable
internal fun Day(
    day: DayView,
    id: String = "on",
) {
    val from = day.from()
    val range = day.range()
    val days = (from?.let { "$it-" } ?: "") + day.on()
    val changes = day.changes(LocalWords.current)
    DayPicker(attrs = {
        classes("day-control")
        id("$id-picker-$days")
        hxPreserve()
        data("single", day.single())
        range?.let { data("range", it) }
        data("changes", changes)
    }) {
        Form(attrs = {
            classes("on")
            method(FormMethod.Get)
            (if (from == null) day.single() else range)?.let { action(it) }
        }) {
            if (from == null) {
                Label(forId = id) { Say("day.label") }
            } else {
                Label(forId = "$id-from") { Say("day.label") }
                Text(" ")
                DateBox("$id-from", "from", from)
                Text(" ")
                Label(forId = id, attrs = { classes("second") }) { Say("day.label.second") }
            }
            Text(" ")
            DateBox(id, if (from == null) "on" else "to", day.on())
            day.occurrence()?.let { occurrence ->
                Text(" ")
                Input(InputType.Hidden) {
                    name("occurrence")
                    value(occurrence)
                }
            }
            Text(" ")
            Button(attrs = { classes("go") }) { Say("day.go") }
        }
    }
}

@Composable
private fun DateBox(
    id: String,
    name: String,
    value: String,
) {
    Input(InputType.Date) {
        id(id)
        name(name)
        classes("box")
        value(value)
        required()
    }
}
