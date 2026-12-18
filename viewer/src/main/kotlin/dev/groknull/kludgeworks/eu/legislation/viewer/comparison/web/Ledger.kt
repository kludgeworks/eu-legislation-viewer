// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.NeighbourView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenoteView
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalElement
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Details
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Summary
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Swap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.U
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxGet
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxSwap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTarget
import dev.groknull.kludgeworks.eu.legislation.viewer.site.hxTrigger
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/**
 * Writes a neighbour of a difference as a row of the Synopsis ledger. The neighbour is an
 * occurrence that is the same in both texts, so both columns show it as the later text has it. The
 * last column shows what last made the occurrence as it is and from when that change applies.
 */
@Composable
internal fun Neighbour(
    occurrence: Difference.Sibling,
    element: Element,
    history: SidenoteView.History?,
) {
    Div(attrs = {
        classes("ledger-row")
        data("kind", "same")
        role("row")
    }) {
        LedgerCell("provision") { Text(DifferencesView.cited(occurrence)) }
        LedgerCell("from") { LegalElement(element) }
        LedgerCell("to") { LegalElement(element) }
        LedgerCell("history") { if (history != null) History(history) }
    }
}

/** Writes the rows of the occurrences of a fold of the Synopsis, which the reader opened in place. */
@Composable
internal fun Neighbours(rows: List<NeighbourView>) {
    for (row in rows) {
        Neighbour(row.occurrence(), row.element(), row.history())
    }
}

/**
 * Writes a fold of the Synopsis. A fold of occurrences that are the same in both texts opens in
 * place: htmx loads its rows from [same], followed by the query of the fold. Where [same] is empty,
 * the fold does not open: an act filter leaves out occurrences that are different in the two texts.
 */
@Composable
internal fun LedgerFold(
    fold: DifferencesView.Fold,
    same: String,
) {
    if (same.isEmpty()) {
        Div(attrs = {
            classes("ledger-fold")
            role("row")
        }) {
            Span(attrs = { role("cell") }) { Say(fold.said()) }
        }
        return
    }
    Details(attrs = {
        classes("ledger-fold")
        role("row")
        hxGet(same + "&" + fold.query())
        hxTrigger("toggle once")
        hxTarget("find .ledger-fold-rows")
        hxSwap(Swap.InnerHtml)
    }) {
        Summary(attrs = {
            classes("fold-line")
            role("cell")
        }) {
            Say(fold.said())
            Span(attrs = { classes("show") }) {
                Text(" · ")
                U(attrs = { classes("shows") }) { Say("fold.show") }
            }
        }
        Div(attrs = { classes("ledger-fold-rows") }) {
            P(attrs = { classes("status") }) { Say("fold.loading") }
        }
    }
}

/** Writes a cell of a row of the ledger, with the class of its column. */
@Composable
private fun LedgerCell(
    column: String,
    content: @Composable () -> Unit,
) {
    Div(attrs = {
        classes(column, "cell")
        role("cell")
    }) { content() }
}

/** Writes what last made an occurrence as it is and, after " · ", from when that change applies. */
@Composable
private fun History(history: SidenoteView.History) {
    Say(history.said())
    history.applies()?.let {
        Text(" · ")
        Say(it)
    }
}
