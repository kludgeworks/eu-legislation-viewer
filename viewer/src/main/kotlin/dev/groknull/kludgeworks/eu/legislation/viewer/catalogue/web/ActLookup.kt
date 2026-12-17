// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ActLookupPage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Swap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabelledBy
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxBoostInherited
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxGet
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxReplaceUrl
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxSelect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxSwap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTarget
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTrigger
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import dev.groknull.kludgeworks.eu.legislation.viewer.site.sseClose
import dev.groknull.kludgeworks.eu.legislation.viewer.site.sseConnect
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section

@Composable
internal fun ActLookup(lookup: ActLookupPage) {
    Div(attrs = {
        id("page")
        classes("act-page", "act-lookup")
        hxBoostInherited()
    }) {
        Div(attrs = {
            id("act-lookup")
            role("status")
            hxGet(lookup.self())
            hxTrigger("done")
            hxReplaceUrl()
            hxTarget("#page")
            hxSelect("#page")
            hxSwap(Swap.OuterHtml)
        }) {
            Looking(lookup.line())
            Div(attrs = {
                sseConnect(lookup.events())
                sseClose("done")
                attr("hidden", "")
            })
        }
    }
}

@Composable
internal fun NoSuchActPanel(eli: String) {
    Section(attrs = {
        classes("failure-panel")
        role("alert")
        ariaLabelledBy("no-act")
    }) {
        Div(attrs = { classes("top") }) {
            H2(attrs = {
                id("no-act")
                classes("what")
            }) { Say("lookup.missing.heading") }
            P(attrs = { classes("meaning") }) { Say(Message.of("lookup.missing.words").with("eli", eli)) }
        }
        Div(attrs = { classes("choices") }) {
            A(href = "/", attrs = { classes("button") }) { Say("lookup.missing.find") }
        }
    }
}

@Composable
internal fun NoSuchAct(eli: String) {
    Div(attrs = {
        id("page")
        classes("act-page", "act-lookup")
    }) { NoSuchActPanel(eli) }
}
