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
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Text

/** Writes the days and the amending acts that the comparison covers. */
@Composable
internal fun Period(compare: CompareView) {
    Section(attrs = {
        classes("selection", "period")
        ariaLabelledBy("compare-head")
    }) {
        H2(attrs = {
            classes("heading")
            id("compare-head")
        }) { Say(compare.heading()) }
        Day(compare.picker())
        P(attrs = { classes("said") }) {
            B(attrs = { classes("days") }) { Say(compare.days()) }
            compare.said()?.let { summary ->
                Text(" ")
                Say(summary)
            }
        }
        compare.whole()?.let { whole ->
            P(attrs = { classes("said") }) {
                A(whole, attrs = {
                    classes("whole")
                    data("view", "differences")
                }) { Say("compare.whole") }
            }
        }
    }
}
