// SPDX-License-Identifier: MIT
@file:JvmName("TextSlots")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.FailureView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.P

@Composable
internal fun TextArriving() {
    TextSlot { P(attrs = { classes("status") }) { Say("text.arriving") } }
}

@Composable
internal fun TextFailed(failure: FailureView) {
    TextSlot { FailurePanel(failure) }
}

@Composable
private fun TextSlot(content: @Composable () -> Unit) {
    Div(attrs = {
        id("text")
        classes("text-slot")
    }) { content() }
}
