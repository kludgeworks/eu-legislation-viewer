// SPDX-License-Identifier: MIT
@file:JvmName("PreparingViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.MastheadView
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.PreparingView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Noscript
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Swap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaHidden
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabelledBy
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLive
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxBoostInherited
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxGet
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxSelect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxSwap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTarget
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTrigger
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxVals
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteDocument
import dev.groknull.kludgeworks.eu.legislation.viewer.site.sseClose
import dev.groknull.kludgeworks.eu.legislation.viewer.site.sseConnect
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.attributes.ARel
import org.jetbrains.compose.web.attributes.rel
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Aside
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Meta
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.TagElement
import org.jetbrains.compose.web.dom.Text
import org.springframework.experimental.compose.servlet.ComposeHtml

/** Shows an act or comparison while its texts are prepared. */
@Composable
internal fun Preparing(
    masthead: MastheadView,
    preparing: PreparingView,
    results: Frame.Results?,
) {
    Div(attrs = {
        id("page")
        classes("act-page")
        hxBoostInherited()
    }) {
        Masthead(masthead)
        Div(attrs = {
            classes("preparing")
            hxGet(preparing.self())
            hxTrigger("render, done")
            hxVals("""{"prepared": true}""")
            hxTarget("#page")
            hxSelect("#page")
            hxSwap(Swap.OuterMorph)
        }) {
            Work(preparing)
            Known(preparing, results)
            Div(attrs = {
                sseConnect(preparing.events())
                sseClose("done")
                attr("hidden", "")
            })
        }
    }
}

@Composable
private fun Work(preparing: PreparingView) {
    Section(attrs = {
        classes("work")
        ariaLabelledBy("preparing-head")
    }) {
        P(attrs = {
            id("told")
            classes("visually-hidden")
            ariaLive("polite")
        }) { Say(preparing.progress().counts()) }
        H2(attrs = {
            id("preparing-head")
            classes("topic")
        }) { Say("preparing.heading") }
        P(attrs = { classes("said") }) { Say(preparing.asked()) }
        Progress(preparing.progress())
        P(attrs = { classes("exit") }) { Say("preparing.leave") }
    }
}

@Composable
private fun Known(
    preparing: PreparingView,
    results: Frame.Results?,
) {
    Aside(attrs = { ariaLabelledBy("known-head") }) {
        H2(attrs = {
            id("known-head")
            classes("topic")
        }) { Say("preparing.known") }
        TagElement<HTMLElement>("dl", { classes("list") }) {
            for (fact in preparing.known()) {
                TagElement<HTMLElement>("dt", { classes("term") }) { Say(fact.term()) }
                for (detail in fact.details()) {
                    TagElement<HTMLElement>("dd", { classes("detail") }) { Say(detail) }
                }
            }
        }
        H2(attrs = { classes("topic") }) { Say("preparing.wait") }
        P(attrs = { classes("other") }) {
            A(preparing.eurLex(), attrs = { rel(ARel.External) }) {
                Say("failure.action.eurLex")
                Span(attrs = { ariaHidden() }) { Text(" ↗") }
                Span(attrs = { classes("visually-hidden") }) {
                    Text(" ")
                    Say("journal.opens")
                }
            }
            Say("preparing.wait.eurLex")
        }
        if (results != null) {
            P(attrs = { classes("other") }) {
                A(results.href()) {
                    Say(Message.of("failure.action.results").with("words", results.words()))
                }
            }
        }
    }
}

internal fun preparingDocument(
    frame: Frame,
    title: String,
    masthead: MastheadView,
    preparing: PreparingView,
): ComposeHtml =
    siteDocument(frame, title, head = {
        // Keep the refresh in the head so a boosted swap cannot activate it.
        Noscript {
            Meta {
                attr("http-equiv", "refresh")
                attr("content", "5")
            }
        }
    }) { Preparing(masthead, preparing, frame.results()) }
