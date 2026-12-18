// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.CompareView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabelledBy
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.B
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.Ol
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Text

@Composable
internal fun CompareSteps(compare: CompareView) {
    Section({
        classes("compare-steps")
        ariaLabelledBy("steps-head")
    }) {
        H2({
            id("steps-head")
            classes("title")
        }) { Say("compare.steps") }
        Ol({ classes("steps") }) {
            for (line in compare.steps()) {
                Li({
                    classes("step")
                    line.tone()?.let { data("tone", it) }
                }) {
                    B {
                        val href = line.href()
                        if (href == null) Text(line.act()) else A(href) { Text(line.act()) }
                    }
                    Text(" ")
                    Say(line.words())
                    line.statement()?.let {
                        Text(" ")
                        Say(it)
                    }
                    line.change()?.let {
                        Text(" ")
                        A(it) { Say("change.see") }
                    }
                }
            }
        }
    }
}
