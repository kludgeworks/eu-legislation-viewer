// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HomePage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Swap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Template
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaHidden
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxGet
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxPushUrl
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxSwap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTarget
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTrigger
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import dev.groknull.kludgeworks.eu.legislation.viewer.site.sseClose
import dev.groknull.kludgeworks.eu.legislation.viewer.site.sseConnect
import org.jetbrains.compose.web.attributes.ARel
import org.jetbrains.compose.web.attributes.rel
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Footer
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

@Composable
internal fun Home(home: HomePage) =
    Div(attrs = { classes("home-page") }) {
        H1(attrs = { classes("purpose") }) { Say("home.heading") }
        FindAct(home.typed(), home.examples())
        when (home) {
            is HomePage.Empty -> Unit
            is HomePage.LookingUp -> HomeLooking(home)
            is HomePage.NoAnswer -> Unanswered(home.unanswered())
            is HomePage.None -> NoResults(home.none())
            is HomePage.Results -> SearchResults(home)
        }
        val label = said("home.about.label")
        Section(attrs = {
            classes("about")
            ariaLabel(label)
        }) {
            val parts =
                listOf(
                    "home.about.is.heading" to "home.about.is.words",
                    "home.about.adds.heading" to "home.about.adds.words",
                    "home.about.not.heading" to "home.about.not.words",
                )
            for ((heading, words) in parts) {
                Div(attrs = { classes("part") }) {
                    H2(attrs = { classes("topic") }) { Say(heading) }
                    P(attrs = { classes("said") }) { Say(words) }
                }
            }
        }
        Footer(attrs = { classes("foot") }) {
            A(href = "/about") { Say("home.foot.about") }
            Text(" · ")
            A(href = "/about#privacy") { Say("home.foot.privacy") }
            Text(" · ")
            A(href = "/api/docs") { Say("home.foot.api") }
            Text(" · ")
            A(href = "https://github.com/kludgeworks/eu-legislation-viewer/issues", attrs = { rel(ARel.External) }) {
                Say("home.foot.issues")
                Span(attrs = { ariaHidden() }) { Text(" ↗") }
                Span(attrs = { classes("visually-hidden") }) {
                    Text(" ")
                    Say("home.foot.issues.opens")
                }
            }
        }
    }

@Composable
private fun HomeLooking(looking: HomePage.LookingUp) =
    Div(attrs = {
        id("looking")
        role("status")
        hxGet(looking.href())
        hxTrigger("done")
        hxPushUrl()
        hxTarget("body")
        hxSwap(Swap.InnerHtml)
    }) {
        Looking(looking.line())
        Template(attrs = { classes("failed") }) { Unanswered(looking.unanswered()) }
        Div(attrs = {
            sseConnect(looking.events())
            sseClose("done")
            attr("hidden", "")
        })
    }

@Composable
internal fun NoResults(message: Message) =
    P(attrs = {
        classes("none")
        role("status")
    }) { Say(message) }
