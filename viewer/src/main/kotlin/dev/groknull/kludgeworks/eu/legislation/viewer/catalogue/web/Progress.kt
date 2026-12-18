// SPDX-License-Identifier: MIT
@file:JvmName("PreparationProgress")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.PreparingView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ElapsedTime
import dev.groknull.kludgeworks.eu.legislation.viewer.site.LocalWords
import dev.groknull.kludgeworks.eu.legislation.viewer.site.RotatingAside
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Strong
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Time
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaBusy
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaHidden
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.Ol
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Progress as ProgressMeter

/** Shows the state of the preparation and how long it has taken. */
@Composable
internal fun Progress(progress: PreparingView.Progress) {
    Div(attrs = {
        id("progress")
        classes("progress")
        ariaBusy()
    }) {
        val waiting = progress.waiting()
        if (waiting != null) {
            val asides = progress.asides(LocalWords.current)
            Div(attrs = { classes("queue") }) {
                P(attrs = { classes("calm") }) {
                    Strong { Say("progress.waiting.heading") }
                    Text(" ")
                    Say(waiting)
                }
                RotatingAside(attrs = {
                    classes("joke")
                    ariaHidden()
                    attr("asides", asides)
                }) { Say(PreparingView.Progress.ASIDES.first()) }
            }
        } else {
            Phases(progress)
        }
        P(attrs = { classes("time") }) {
            Say("progress.elapsed")
            Text(" ")
            ElapsedTime(attrs = { attr("seconds", progress.seconds().toString()) }) {
                Time(attrs = { attr("datetime", "PT${progress.seconds()}S") }) {
                    Text(progress.elapsed())
                }
            }
            Text(" · ")
            Say(progress.counts())
        }
    }
}

@Composable
private fun Phases(progress: PreparingView.Progress) {
    Ol(attrs = { classes("phases") }) {
        Li(attrs = { classes("phase") }) {
            Strong(attrs = { classes("step") }) { Say("progress.phase.convert") }
            for (line in progress.running()) {
                P(attrs = { classes("now") }) { Say(line) }
            }
            ProgressMeter(attrs = {
                classes("meter")
                attr("value", progress.settled().toString())
                attr("max", progress.size().toString())
            }) { Say(progress.counts()) }
        }
        Li(attrs = { classes("phase") }) {
            Strong(attrs = { classes("step") }) { Say("progress.phase.match") }
            P(attrs = { classes("now") }) { Say("progress.phase.match.when") }
        }
        Li(attrs = { classes("phase", "complete") }) {
            Strong(attrs = { classes("step") }) { Say("progress.phase.dates") }
            P(attrs = { classes("now") }) { Say(progress.dates()) }
        }
    }
}
