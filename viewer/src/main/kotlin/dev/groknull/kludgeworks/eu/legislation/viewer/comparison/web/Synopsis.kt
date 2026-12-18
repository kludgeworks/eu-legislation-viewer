// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.ComparedView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SynopsisLedger
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalElement
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.OnDeletedSide
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaHidden
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Nav
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import java.time.LocalDate

/** The kinds of a difference that only the later text, or only the earlier text, has. */
private const val INSERTED = "inserted"
private const val DELETED_KIND = "deleted"

/**
 * Writes the Synopsis view of a comparison in its frame. A ledger aligns the two texts by
 * provision, under a head of four columns that names the two days of the [ledger]. Each provision
 * that differs is a row, with its occurrence in both texts and, in the last column, its sidenote
 * and the links to the difference before and after. The opening of the occurrence that holds the
 * differences is a row of context. The neighbours of a difference are rows that say what last made
 * them as they are; the occurrences between them, and those that an act filter leaves out, are in
 * a fold.
 */
@Composable
internal fun Synopsis(
    view: ComparedView,
    ledger: SynopsisLedger,
) {
    ComparedFrame(view, "synopsis") {
        val label = said("synopsis.label")
        Div(attrs = {
            classes("ledger", "legal-text", "legal-text-consolidated")
            role("table")
            ariaLabel(label)
        }) {
            LedgerHead(ledger)
            for (passage in view.differences().passages()) {
                when (passage) {
                    is DifferencesView.Fold -> SynopsisFold(passage, ledger)
                    is DifferencesView.Lead -> SynopsisLead(passage)
                    is DifferencesView.Shown -> SynopsisShown(passage, view)
                }
            }
        }
    }
}

/** Writes the head of the ledger: the provision, the two texts with their days, and what changed. */
@Composable
private fun LedgerHead(ledger: SynopsisLedger) {
    Div(attrs = {
        classes("ledger-head")
        role("row")
    }) {
        HeadColumn("synopsis.provision")
        HeadColumn("synopsis.from", ledger.from())
        HeadColumn("synopsis.to", ledger.to())
        HeadColumn("synopsis.what")
    }
}

/** Writes a column head of the ledger that says [key] and, for a text, its [day]. */
@Composable
private fun HeadColumn(
    key: String,
    day: LocalDate? = null,
) {
    Div(attrs = {
        classes("column")
        role("columnheader")
    }) {
        Say(key)
        if (day != null) {
            Span(attrs = { classes("day") }) { Say(Message.of("synopsis.day").with("day", day)) }
        }
    }
}

/**
 * Writes a fold of the ledger. When the ledger knows the occurrences beside it, each is a row, and
 * the occurrences between the first and the next are a fold after the first.
 */
@Composable
private fun SynopsisFold(
    fold: DifferencesView.Fold,
    ledger: SynopsisLedger,
) {
    if (!ledger.known(fold)) {
        LedgerFold(fold, ledger.same())
        return
    }
    val beside = fold.beside()
    val between = fold.between()
    for (each in beside) {
        Neighbour(each, ledger.neighbours().getValue(each.eId()), ledger.histories()[each.eId()])
        if (between != null && each === beside.first()) LedgerFold(between, ledger.same())
    }
}

/** Writes the opening of the occurrence that holds the differences, as a row of context. */
@Composable
private fun SynopsisLead(lead: DifferencesView.Lead) {
    Div(attrs = {
        classes("ledger-row")
        data("kind", "lead")
        role("row")
    }) {
        Cell()
        Cell("from") { LegalElement(lead.occurrence()) }
        Cell("to") { LegalElement(lead.occurrence()) }
        Cell()
    }
}

/**
 * Writes a provision that differs as a row of the ledger: its citation and number, the two texts,
 * its sidenote and the moves to the differences around it. A text without the provision says so.
 */
@Composable
private fun SynopsisShown(
    shown: DifferencesView.Shown,
    view: ComparedView,
) {
    val page = view.page()
    val sidenote = view.sidenote(shown)
    val total = view.total()
    val occurrence: @Composable () -> Unit = {
        val element = shown.folded(page)
        if (shown.kind() == DELETED_KIND) OnDeletedSide { LegalElement(element) } else LegalElement(element)
    }
    Div(attrs = {
        classes("ledger-row")
        if (sidenote != null && sidenote.attribution().corrected()) classes("corrected")
        data("kind", shown.kind())
        role("row")
        id("difference-${shown.number()}")
    }) {
        Cell("provision") {
            Text(shown.cited())
            Span(attrs = { classes("n") }) {
                Say(Message.of("synopsis.number").with("number", shown.number()).with("total", total))
            }
        }
        Cell("from") { if (shown.kind() == INSERTED) Absent() else occurrence() }
        Cell("to") {
            when {
                shown.kind() == DELETED_KIND -> Absent()
                shown.annexInserted() -> AnnexFold(shown, page)
                else -> occurrence()
            }
        }
        Cell("what") {
            Sidenote(shown, sidenote, view.pieces(), named = false)
            Moves(shown.number(), total)
        }
    }
}

/** Writes the links to the difference before and after; where there is none, a mark. */
@Composable
private fun Moves(
    number: Int,
    total: Int,
) {
    val label = said("differences.moves")
    Nav(attrs = {
        classes("moves")
        ariaLabel(label)
    }) {
        Move(number > 1, number - 1, "differences.previous", "↑")
        Move(number < total, number + 1, "differences.next", "↓")
    }
}

/** Writes a link to the difference [target], or a mark when [exists] is false. */
@Composable
private fun Move(
    exists: Boolean,
    target: Int,
    key: String,
    arrow: String,
) {
    if (!exists) {
        Span(attrs = {
            classes("none")
            ariaHidden()
        }) { Text(arrow) }
        return
    }
    val label = said(key)
    A(href = "#difference-$target", attrs = {
        classes("move")
        ariaLabel(label)
    }) { Text(arrow) }
}

/** Writes that a text does not have the provision on its day. */
@Composable
private fun Absent() {
    P(attrs = { classes("absent") }) { Say("difference.absent") }
}

/** Writes a cell of the ledger, with the class of its [column] if it has one. */
@Composable
private fun Cell(
    column: String? = null,
    content: @Composable () -> Unit = {},
) {
    Div(attrs = {
        if (column != null) classes(column)
        classes("cell")
        role("cell")
    }) { content() }
}
