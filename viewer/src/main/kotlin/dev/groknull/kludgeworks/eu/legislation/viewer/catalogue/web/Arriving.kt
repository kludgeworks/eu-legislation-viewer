// SPDX-License-Identifier: MIT
@file:JvmName("Arriving")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ArrivingView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.P

@Composable
internal fun Arriving(arriving: ArrivingView) {
    Div({
        classes("arriving")
        role("status")
    }) { P(attrs = { classes("said") }) { Say(arriving.notice()) } }
}
