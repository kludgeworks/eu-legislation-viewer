// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AmendingPage
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.MastheadView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaHidden
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabelledBy
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxBoostInherited
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

@Composable
internal fun Amending(
    masthead: MastheadView,
    page: AmendingPage,
) {
    Div(attrs = {
        id("page")
        classes("act-page")
        data("view", "history")
        hxBoostInherited("target:#page select:#page swap:outerHTML")
    }) {
        Skeletons()
        Masthead(masthead)
        AmendingSection(page)
    }
}

@Composable
private fun AmendingSection(page: AmendingPage) {
    Section(attrs = {
        classes("amending-page")
        ariaLabelledBy("amending-head")
    }) {
        P(attrs = { classes("crumb") }) {
            A(href = page.history()) {
                Span(attrs = { ariaHidden() }) { Text("‹ ") }
                Say(page.crumb())
            }
        }
        H2(attrs = {
            classes("title")
            id("amending-head")
        }) { Say(page.heading()) }
        AmendingSubject(page)
        Day(page.picker())
        AmendingStatus(page.day(), page.state(), page.clause())
        if (page.groups().isNotEmpty()) {
            ChangeGroups(page.groups())
        }
        val unordered = page.unordered()
        if (page.sequences().isNotEmpty() && unordered != null) {
            P(attrs = { classes("hint") }) { Say(unordered) }
        }
        for (sequence in page.sequences()) {
            ChangeSequence(sequence, open = page.open())
        }
        if (page.corrigenda().isNotEmpty()) {
            H2(attrs = {
                classes("title")
                id("corrigenda")
            }) { Say("amending.corrigenda.heading") }
            Corrigenda(page.corrigenda())
        }
    }
}

@Composable
private fun AmendingSubject(page: AmendingPage) {
    P(attrs = { classes("subject") }) {
        page.subject()?.let { subject ->
            Span(attrs = { page.subjectLanguage()?.let { lang(it) } }) { Text(subject) }
            Text(" · ")
        }
        JournalLink(page.eurLex(), page.journal())
    }
}
