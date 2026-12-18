// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenotePieces
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenoteView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Details
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Summary
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Template
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import org.jetbrains.compose.web.dom.Aside
import org.jetbrains.compose.web.dom.B
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul

/**
 * Writes the sidenote of a difference: its number and its occurrence, what happened, which acts
 * made it and when each applies. The Differences view and the Whole text view have it beside the
 * difference. The Synopsis has it in the last column, and names the occurrence in its own column
 * (`named` false). Its bar has the colour of the kind of the difference. Where a change does not
 * apply on the later day of the comparison yet, the bar is amber and a line says so.
 *
 * Where the view sends the pieces that the sidenotes repeat once for all of them (`pieces`),
 * js/sidenotes.js sets the hover of who made it and the fold of the dates from there.
 */
@Composable
internal fun Sidenote(
    shown: DifferencesView.Shown,
    sidenote: SidenoteView?,
    pieces: SidenotePieces?,
    named: Boolean,
) {
    Aside(attrs = {
        classes("sidenote")
        data("kind", shown.kind())
        if (sidenote != null && sidenote.warns()) data("tone", "warn")
    }) {
        B(attrs = { classes("number") }) { Text(shown.number().toString()) }
        val occurrence = shown.named()
        if (named && occurrence != null) {
            Text(" ")
            Span(attrs = { classes("named") }) { Say(occurrence) }
        }
        val made = sidenote?.made()
        if (made != null) {
            Text(" ")
            Made(made, pieces?.published(sidenote), sidenote.published())
        }
        // Shows what happened, unless the line about who made it already says it all. Example:
        // "Inserted by 2019/1583".
        if (sidenote == null || (made == null && sidenote.cells().isEmpty())) {
            Text(" ")
            Span(attrs = { classes("label") }) { Say(shown.label()) }
        }
        if (sidenote != null) {
            Prospective(sidenote.prospective())
            SidenoteDates(sidenote.dates(), pieces?.dates(sidenote))
            CellNotes(sidenote.cells(), pieces)
        }
    }
}

/**
 * Writes who made a difference or a line of a table. Its hover lists how the acts were published:
 * from the shared piece `piece` where the view sends it, else from `published`.
 */
@Composable
private fun Made(
    made: Message,
    piece: String?,
    published: String?,
) {
    if (piece != null) {
        MadeBy(attrs = {
            classes("made")
            data("published", piece)
        }) { Say(made) }
    } else {
        Span(attrs = {
            classes("made")
            published?.let { title(it) }
        }) { Say(made) }
    }
}

/** Writes that a change does not apply on the later day of the comparison yet, if it does not. */
@Composable
private fun Prospective(prospective: Message?) {
    if (prospective != null) {
        Text(" ")
        Span(attrs = { classes("prospective") }) { Say(prospective) }
    }
}

/** Writes the lines of a sidenote for the cells and the rows of a table. */
@Composable
private fun CellNotes(
    cells: List<SidenoteView.CellNote>,
    pieces: SidenotePieces?,
) {
    if (cells.isEmpty()) return
    Ul(attrs = { classes("cell-notes") }) {
        for (cell in cells) {
            Li(attrs = {
                classes("cell-note")
                data("cell", cell.cellIds().joinToString(" "))
            }) {
                Made(cell.made(), pieces?.published(cell), cell.published())
                Prospective(cell.prospective())
                SidenoteDates(cell.dates(), pieces?.dates(cell))
            }
        }
    }
}

/**
 * Writes the date lines of a sidenote, or of one cell line of a sidenote: one line for each act,
 * and each line starts with the act. Six or more lines go into a fold. Where the view sends the
 * lines once for all the sidenotes (`shared`), js/sidenotes.js fills the fold from there when the
 * reader opens it.
 */
@Composable
internal fun SidenoteDates(
    dates: List<Message>,
    shared: String?,
) {
    when {
        shared != null -> {
            Text(" ")
            SharedDates(attrs = { data("dates", shared) }) {
                Details(attrs = { classes("dates") }) { DatesLine(dates.size) }
            }
        }

        dates.size >= SidenotePieces.FOLDED -> {
            Text(" ")
            Details(attrs = { classes("dates") }) {
                DatesLine(dates.size)
                AppliesLines(dates)
            }
        }

        else -> {
            AppliesLines(dates)
        }
    }
}

/** Writes the line of a fold of dates: how many there are, and how to show them. */
@Composable
private fun DatesLine(count: Int) {
    Summary(attrs = { classes("dates-line") }) {
        Say(Message.of("sidenote.dates").with("count", count))
        Text(" · ")
        Span(attrs = { classes("show") }) { Say("sidenote.dates.show") }
    }
}

@Composable
private fun AppliesLines(dates: List<Message>) {
    for (applies in dates) {
        Text(" ")
        Span(attrs = { classes("applies") }) { Say(applies) }
    }
}

/**
 * Writes the pieces that the sidenotes of the view repeat, each once. A template holds them, so they
 * are not shown or found by themselves: js/sidenotes.js copies each where a sidenote names it by id.
 * It comes before the differences, so a piece is here when its sidenote is.
 */
@Composable
internal fun SidenotePiecesTemplate(pieces: SidenotePieces) {
    Template(attrs = { id("sidenote-pieces") }) {
        for ((id, published) in pieces.published()) {
            Span(attrs = { id(id) }) { Text(published) }
        }
        for ((id, dates) in pieces.dates()) {
            Div(attrs = { id(id) }) {
                for (applies in dates) {
                    Span(attrs = { classes("applies") }) { Say(applies) }
                }
            }
        }
    }
}
