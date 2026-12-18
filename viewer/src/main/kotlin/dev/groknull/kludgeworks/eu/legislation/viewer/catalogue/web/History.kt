// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HistoryPage
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.MastheadView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxBoostInherited
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Text

@Composable
internal fun History(
    masthead: MastheadView,
    page: HistoryPage,
) {
    Div(attrs = {
        id("page")
        classes("act-page")
        data("view", "history")
        hxBoostInherited("target:#page select:#page swap:outerMorph")
    }) {
        Skeletons()
        Masthead(masthead)
        HistorySection(page)
    }
}

@Composable
private fun HistorySection(page: HistoryPage) {
    val label = said("history.label")
    Section(attrs = {
        classes("history-page")
        ariaLabel(label)
    }) {
        Div(attrs = { classes("day-row") }) {
            Day(page.picker())
            page.today()?.let { today ->
                Text(" ")
                A(href = today, attrs = { classes("today") }) { Say("history.today") }
            }
        }
        when (page) {
            is HistoryPage.OnADay -> ActStatus(page.day(), page.state(), page.read())
            is HistoryPage.BetweenTwoDays -> DaysBetween(page.first(), page.day(), page.said(), page.compare())
        }
        AmendingActs(page)
        if (page.corrigenda().isNotEmpty()) {
            H2(attrs = {
                classes("title")
                id("corrigenda")
            }) { Say("history.corrigenda.heading") }
            P(attrs = { classes("hint") }) { Say("history.corrigenda.hint") }
            Corrigenda(page.corrigenda())
        }
    }
}
