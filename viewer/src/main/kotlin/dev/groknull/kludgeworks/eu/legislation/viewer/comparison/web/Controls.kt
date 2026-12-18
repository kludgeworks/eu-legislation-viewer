// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.ControlsView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Del
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Ins
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaCurrent
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.B
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Nav
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/**
 * Writes the controls of a comparison. There is one link for each view: Differences, Whole text
 * and Synopsis. The view that shows is marked current. Then the controls say how many provisions
 * differ. If one act made every difference, the summary names it. At the end, a legend says what
 * the edits on the page mean: it lists only the kinds that the page shows.
 */
@Composable
internal fun Controls(
    differences: DifferencesView,
    views: List<ControlsView.ViewLink>,
    legend: ControlsView.Legend,
) {
    Div(attrs = { classes("controls") }) {
        val label = said("differences.views")
        Nav(attrs = {
            classes("views")
            ariaLabel(label)
        }) {
            views.forEachIndexed { index, view ->
                if (index > 0) Text(" ")
                A(href = view.href(), attrs = {
                    classes("view")
                    data("view", view.code())
                    if (view.on()) ariaCurrent("page")
                }) { Say(view.label()) }
            }
        }
        B { Say(differences.count()) }
        Text(" ")
        legend.by()?.let { act ->
            Span(attrs = { classes("by") }) { Say(Message.of("differences.by").with("act", act)) }
        }
        Text(" ")
        Legend(legend)
    }
}

/** Writes the legend: one sample of each kind of edit that the page shows, if it shows one. */
@Composable
private fun Legend(legend: ControlsView.Legend) {
    if (!legend.inserted() && !legend.deleted() && !legend.corrected()) return
    val label = said("differences.legend")
    Span(attrs = {
        classes("legend")
        ariaLabel(label)
    }) {
        if (legend.inserted()) Ins(attrs = { classes("diff") }) { Say("differences.legend.inserted") }
        Text(" ")
        if (legend.deleted()) Del(attrs = { classes("diff") }) { Say("differences.legend.deleted") }
        Text(" ")
        if (legend.corrected()) {
            Span(attrs = { classes("corrected") }) {
                Ins(attrs = { classes("diff") }) { Say("differences.legend.corrigendum") }
            }
        }
    }
}
