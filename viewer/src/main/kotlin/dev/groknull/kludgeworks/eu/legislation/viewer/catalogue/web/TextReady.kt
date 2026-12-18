// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.DivergenceNotesView.DivergenceNote
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ReadPage
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.TagsView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ActOutline
import dev.groknull.kludgeworks.eu.legislation.viewer.site.DivergenceNotes
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Noscript
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ProvisionLinks
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Swap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Template
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaHidden
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabelledBy
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxGet
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxPreserve
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxSwap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTrigger
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.attributes.ARel
import org.jetbrains.compose.web.attributes.rel
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Nav
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** Shows the outline and loads the built text from the content module. */
@Composable
internal fun TextReady(ready: ReadPage.TextRegion.Ready) {
    Div(attrs = {
        id("text")
        classes("text-slot", "outlined", "read-text")
    }) {
        TextOutline(ready)
        TextTags(ready.tags())
        TextProvisionLinks(ready)
        Text(" ")
        DivergenceNotes(attrs = {
            classes("declared")
            attr("hidden", "")
        }) {
            Text(" ")
            for (note in ready.divergenceNotes().divergenceNotes()) {
                if (note.pending()) PendingNote(note) else ProspectiveNote(note)
            }
        }
        TextColumn(ready)
    }
}

@Composable
private fun TextOutline(ready: ReadPage.TextRegion.Ready) {
    val label = said("outline.label")
    ActOutline(attrs = {
        id("outline-${ready.key()}")
        hxPreserve()
    }) {
        Nav(attrs = {
            classes("outline")
            ariaLabel(label)
        }) {
            Div(attrs = { classes("outline-top") }) {
                P(attrs = { classes("outline-head") }) { Say("outline.label") }
                P(attrs = {
                    classes("outline-follow")
                    attr("hidden", "")
                }) {
                    Span(attrs = { classes("where") }) {}
                }
            }
            val entries = ready.outline().entries()
            if (entries.isEmpty()) {
                P(attrs = { classes("status") }) { Say("outline.none") }
            } else {
                Outline(entries, open = true)
            }
        }
    }
}

@Composable
private fun TextTags(tags: TagsView) {
    Div(attrs = {
        classes("tags")
        attr("hidden", "")
    }) {
        tags.tags().forEachIndexed { index, tag ->
            if (index > 0) Text(" ")
            val applies = tag.applies()?.let { said(it) }
            Span(attrs = {
                data("act", tag.act())
                applies?.let { data("applies", it) }
            }) {}
        }
    }
}

@Composable
private fun TextProvisionLinks(ready: ReadPage.TextRegion.Ready) {
    ProvisionLinks(attrs = {
        attr("hidden", "")
        data("href", ready.provision())
    }) {
        Text(" ")
        for (provision in ready.provisions()) {
            Span(attrs = { data("provision", provision) }) {}
            Text(" ")
        }
    }
}

@Composable
private fun PendingNote(note: DivergenceNote) {
    P(attrs = {
        classes("pending-note")
        data("occurrence", note.occurrence())
        if (note.holds()) data("end", "")
    }) {
        Span(attrs = { classes("pending-note-kind") }) { Say("note.notInText") }
        note.words()?.let { Say(it) }
        Text(" · ")
        NoteAct(note)
    }
}

@Composable
private fun ProspectiveNote(note: DivergenceNote) {
    P(attrs = {
        classes("prospective-note")
        data("occurrence", note.occurrence())
        if (note.holds()) data("heading", "")
    }) {
        NoteAct(note)
        Text(" · ")
        Say(requireNotNull(note.words()))
    }
}

@Composable
private fun NoteAct(note: DivergenceNote) {
    A(note.href(), attrs = { classes("act") }) { Text(note.act()) }
}

@Composable
private fun TextColumn(ready: ReadPage.TextRegion.Ready) {
    Div(attrs = {
        id(ready.key())
        classes("text-column")
        hxPreserve()
        hxGet(ready.content())
        hxTrigger("load")
        hxSwap(Swap.InnerHtml)
    }) {
        P(attrs = { classes("status") }) { Say("text.loading") }
        Noscript { P { A(ready.content()) { Say("text.link") } } }
        Template(attrs = { classes("failed") }) {
            TextLoadFailure(ready)
        }
    }
}

@Composable
private fun TextLoadFailure(ready: ReadPage.TextRegion.Ready) {
    Section(attrs = {
        classes("failure-panel", "fault")
        role("alert")
        ariaLabelledBy("text-failed")
    }) {
        Div(attrs = { classes("top") }) {
            H2(attrs = {
                id("text-failed")
                classes("what")
            }) { Say("text.failed.heading") }
            P(attrs = { classes("meaning") }) { Say("text.failed.words") }
        }
        Div(attrs = { classes("choices") }) {
            A(ready.self(), attrs = { classes("button") }) { Say("failure.retry") }
            Text(" ")
            A(ready.eurLex(), attrs = { rel(ARel.External) }) {
                Say("failure.action.eurLex")
                Span(attrs = { ariaHidden() }) { Text(" ↗") }
                Span(attrs = { classes("visually-hidden") }) {
                    Text(" ")
                    Say("journal.opens")
                }
            }
        }
    }
}
