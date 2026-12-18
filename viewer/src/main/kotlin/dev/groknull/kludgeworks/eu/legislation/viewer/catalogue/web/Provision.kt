// SPDX-License-Identifier: MIT
@file:JvmName("Provision")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ProvisionView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Aside
import org.jetbrains.compose.web.dom.B
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul

@Composable
internal fun Provision(provision: ProvisionView) {
    val label = said(provision.heading())
    Aside({
        classes("provision-history")
        ariaLabel(label)
    }) {
        P(attrs = { classes("provision-head") }) {
            B { Say(provision.heading()) }
            provision.count()?.let {
                Text(" · ")
                Say(it)
            }
        }
        if (provision.lines().isNotEmpty()) {
            Ul(attrs = { classes("provision-changes") }) {
                for (line in provision.lines()) ProvisionLine(line)
            }
        }
        provision.unknown()?.let { P(attrs = { classes("provision-said") }) { Say(it) } }
        provision.compare()?.let { href ->
            P(attrs = { classes("provision-said") }) { A(href, { classes("button") }) { Say("provision.compare") } }
        }
    }
}

@Composable
private fun ProvisionLine(line: ProvisionView.Line) {
    Li({
        classes("provision-change")
        data("tone", line.tone().orEmpty())
    }) {
        B {
            val href = line.href()
            if (href == null) Text(line.act()) else A(href, { classes("provision-ref") }) { Text(line.act()) }
        }
        Text(" ")
        Say(line.words())
        line.statement()?.let {
            Text(" ")
            Say(it)
        }
        line.change()?.let {
            Text(" ")
            A(it, { classes("provision-ref") }) { Say("change.see") }
        }
    }
}
