// SPDX-License-Identifier: MIT
@file:JvmName("Masthead")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.MastheadView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Details
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Summary
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaCurrent
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaDisabled
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaHidden
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import dev.groknull.kludgeworks.eu.legislation.viewer.site.sseConnect
import org.jetbrains.compose.web.attributes.ARel
import org.jetbrains.compose.web.attributes.rel
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.Header
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.Nav
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul

/** Writes the act's head and, when available, the notice placeholder and stream. */
@Composable
internal fun Masthead(masthead: MastheadView) {
    val titleLanguage = masthead.titleLanguage()
    Header(attrs = { classes("act-head") }) {
        Div {
            H1(attrs = {
                classes("name")
                titleLanguage?.let { lang(it) }
            }) { Text(masthead.title()) }
            masthead.subject()?.let { subject ->
                P(attrs = {
                    classes("subject")
                    titleLanguage?.let { lang(it) }
                }) { Text(subject) }
            }
            Div(attrs = { classes("ids") }) {
                Identifier(masthead.eliHref(), masthead.eli(), said("mast.eli"))
                Text(" ")
                Identifier(masthead.celexHref(), masthead.celex(), said("mast.celex"))
                LanguageMenu(masthead)
            }
        }
        ModeTabs(masthead)
    }
    masthead.notices()?.let { notices ->
        Div(attrs = {
            id("notice")
            attr("hidden", "")
        })
        Div(attrs = {
            sseConnect(notices)
            attr("hidden", "")
        })
    }
}

@Composable
private fun Identifier(
    href: String,
    identifier: String,
    label: String,
) {
    A(href, attrs = {
        classes("mono", "id")
        rel(ARel.External)
        title(label)
    }) {
        Text(identifier)
        Span(attrs = {
            classes("arrow")
            ariaHidden()
        }) { Text(" ↗") }
    }
}

@Composable
private fun LanguageMenu(masthead: MastheadView) {
    val label = said(Message.of("mast.language.label").with("language", masthead.language()))
    Details(attrs = { classes("lang") }) {
        Summary(attrs = {
            classes("current")
            ariaLabel(label)
        }) {
            Span(attrs = { classes("label") }) { Say("mast.language.text") }
            Text(" ${masthead.language()} ▾")
        }
        Div(attrs = { classes("menu") }) {
            Ul(attrs = { classes("choices") }) {
                for (choice in masthead.languages()) {
                    Li { LanguageChoice(choice) }
                }
            }
        }
    }
}

@Composable
private fun LanguageChoice(choice: MastheadView.Choice) {
    val href = choice.href()
    if (href != null) {
        A(href, attrs = {
            classes("choice")
            lang(choice.iso())
            attr("hreflang", choice.iso())
            if (choice.current()) ariaCurrent("page")
        }) { Text(choice.name()) }
    } else {
        val reason = said(requireNotNull(choice.missing()))
        Span(attrs = {
            classes("missing")
            lang(choice.iso())
            title(reason)
            ariaDisabled()
        }) { Text(choice.name()) }
    }
}

@Composable
private fun ModeTabs(masthead: MastheadView) {
    val label = said("mast.mode")
    val read = masthead.read()
    val preparing = masthead.preparing()
    Nav(attrs = {
        classes("mode")
        ariaLabel(label)
    }) {
        HistoryTab(masthead)
        Text(" ")
        if (read != null && !preparing) {
            A(read, attrs = {
                classes("tab")
                data("view", "read")
            }) { Say("mast.read") }
        } else {
            Span(attrs = {
                classes("tab")
                if (read == null) ariaCurrent("page")
                if (preparing) ariaDisabled()
            }) { Say("mast.read") }
        }
    }
}

@Composable
private fun HistoryTab(masthead: MastheadView) {
    val history = masthead.history()
    val preparing = masthead.preparing()
    val empty = history != null && masthead.historyEmpty()
    val emptyTitle = if (empty && !preparing) said("mast.history.empty") else null
    if (history != null && !preparing && !empty) {
        A(history, attrs = {
            classes("tab")
            data("view", "history")
        }) { Say(masthead.historyLabel()) }
    } else {
        Span(attrs = {
            classes("tab")
            if (history == null) ariaCurrent("page")
            if (preparing || empty) ariaDisabled()
            emptyTitle?.let { title(it) }
        }) { Say(masthead.historyLabel()) }
    }
}
