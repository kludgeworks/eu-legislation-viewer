// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.FailureView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Code
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaHidden
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabelledBy
import org.jetbrains.compose.web.attributes.ARel
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.FormMethod
import org.jetbrains.compose.web.attributes.action
import org.jetbrains.compose.web.attributes.method
import org.jetbrains.compose.web.attributes.rel
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.DDescription
import org.jetbrains.compose.web.dom.DList
import org.jetbrains.compose.web.dom.DTerm
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** Explains why a text is unavailable and gives the actions the reader can take. */
@Composable
internal fun FailurePanel(failure: FailureView) {
    Section(attrs = {
        classes("failure-panel")
        if (failure.fault()) classes("fault")
        ariaLabelledBy("failure")
    }) {
        Div(attrs = { classes("top") }) {
            H2(attrs = {
                id("failure")
                classes("what")
            }) { Say(failure.heading()) }
            P(attrs = { classes("meaning") }) { Say(failure.words()) }
        }
        if (failure.facts().isNotEmpty()) {
            DList(attrs = { classes("facts") }) {
                for (fact in failure.facts()) {
                    DTerm(attrs = { classes("term") }) { Say(fact.term()) }
                    DDescription(attrs = { classes("detail") }) { Say(fact.detail()) }
                }
            }
        }
        Div(attrs = { classes("choices") }) {
            failure.retry()?.let { retry ->
                Form(attrs = {
                    classes("again")
                    method(FormMethod.Post)
                    action(retry)
                }) {
                    Button(attrs = {
                        classes("retry")
                        type(ButtonType.Submit)
                    }) { Say("failure.retry") }
                }
            }
            failure.actions().forEachIndexed { index, action ->
                if (index > 0) Text(" ")
                FailureAction(action)
            }
        }
        failure.reference()?.let { reference ->
            P(attrs = { classes("report") }) {
                Say(Message.of("failure.reference").with("reference", Code(reference)))
            }
        }
    }
}

@Composable
private fun FailureAction(action: FailureView.Action) {
    val external = action.external()
    A(action.href(), attrs = {
        if (action.button()) classes("button")
        if (external) rel(ARel.External)
    }) {
        Say(action.label())
        if (external) {
            Span(attrs = { ariaHidden() }) { Text(" ↗") }
            Span(attrs = { classes("visually-hidden") }) {
                Text(" ")
                Say("journal.opens")
            }
        }
    }
}
