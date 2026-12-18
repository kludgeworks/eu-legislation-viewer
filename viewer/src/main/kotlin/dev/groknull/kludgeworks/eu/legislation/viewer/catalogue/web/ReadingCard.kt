// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.CopyText
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Details
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Summary
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaHidden
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.attributes.ARel
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.rel
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Article
import org.jetbrains.compose.web.dom.B
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ReadingCard as Reading

/** Writes the law on the day the reader asked for and the control for another day. */
@Composable
internal fun ReadingCard(reading: Reading) {
    val label = said("read.card.label")
    Section(attrs = {
        classes("selection")
        ariaLabel(label)
    }) {
        Article(attrs = { classes("reading-card") }) {
            Span(attrs = { classes("kind") }) { Say("read.card.kind") }
            Text(" ")
            Span(attrs = { classes("asked") }) {
                Say(Message.of("date.plain").with("day", reading.day()))
            }
            Text(" ")
            ReadingVersion(reading)
            if (reading.status().size() > 0) {
                Text(" ")
                ReadingStatus(reading)
            }
            reading.celex()?.let { celex ->
                Text(" ")
                ReadingSource(celex, reading.eurLex())
            }
            Text(" ")
            Day(reading.picker())
        }
    }
}

@Composable
private fun ReadingVersion(reading: Reading) {
    val version = reading.version()
    Span(attrs = { classes("version") }) {
        if (version.isEmpty()) {
            Text("—")
        } else {
            version.forEachIndexed { index, part ->
                if (index > 0) Text(" · ")
                Say(part)
            }
        }
    }
    if (version.isNotEmpty()) {
        Text(" ")
        Span(attrs = {
            classes("maker")
            reading.published()?.let { title(it) }
        }) {
            reading.made()?.let { Say(it) }
        }
    }
}

@Composable
private fun ReadingStatus(reading: Reading) {
    val status = reading.status()
    Div(attrs = {
        id("status")
        classes("divergences")
        role("note")
    }) {
        P(attrs = { classes("lead") }) {
            Say(Message.of("status.on").with("day", reading.day()))
        }
        status.lines().forEach { StatusLine(it) }
        if (status.more().isNotEmpty()) {
            Details(attrs = { classes("rest") }) {
                Summary(attrs = { classes("all") }) {
                    Say(Message.of("status.showAll").with("count", status.size()))
                }
                status.more().forEach { StatusLine(it) }
            }
        }
    }
}

@Composable
private fun StatusLine(line: Reading.Line) {
    P(attrs = { classes("line") }) {
        B(attrs = { classes("act") }) {
            val href = line.href()
            if (href == null) {
                Text(line.act())
            } else {
                A(href, attrs = { classes("page") }) { Text(line.act()) }
            }
        }
        line.words().forEach { sentence ->
            Text(" ")
            Say(sentence)
        }
    }
}

@Composable
private fun ReadingSource(
    celex: String,
    eurLex: String?,
) {
    CopyText(attrs = {
        classes("celex")
        data("text", celex)
    }) {
        A(eurLex, attrs = {
            classes("mono", "source")
            rel(ARel.External)
        }) {
            Text(celex)
            Span(attrs = { ariaHidden() }) { Text(" ↗") }
            Span(attrs = { classes("visually-hidden") }) {
                Text(" ")
                Say("journal.opens")
            }
        }
        Text(" ")
        Button(attrs = {
            type(ButtonType.Button)
            classes("link")
        }) { Say("read.card.copy") }
    }
}
