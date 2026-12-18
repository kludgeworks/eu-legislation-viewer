// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalElement
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.OnDeletedSide
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Summary
import dev.groknull.kludgeworks.eu.legislation.viewer.site.U
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** The kind of a difference that only the later text has. */
internal const val INSERTED = "inserted"

/** The kind of a difference that only the earlier text has. */
internal const val DELETED = "deleted"

/** The kind of a difference that changes a provision that both texts have. */
internal const val CHANGED = "changed"

/**
 * Writes the occurrence of a difference as it reads, with the runs of its rows that are the same
 * folded. A deleted occurrence has the images of the earlier text.
 */
@Composable
internal fun ShownOccurrence(
    shown: DifferencesView.Shown,
    page: CompareAddress,
) {
    val element = shown.folded(page)
    if (shown.kind() == DELETED) {
        OnDeletedSide { LegalElement(element) }
    } else {
        LegalElement(element)
    }
}

/** Writes the line that says a text does not have the provision on its day. */
@Composable
internal fun Absent() {
    P(attrs = { classes("absent") }) { Say("difference.absent") }
}

/**
 * Writes the line of a fold: what it holds and the word that opens it. In the Synopsis ledger, the
 * line is a [cell] of its row.
 */
@Composable
internal fun FoldLine(
    fold: DifferencesView.Fold,
    cell: Boolean,
) {
    Summary(attrs = {
        classes("fold-line")
        if (cell) role("cell")
    }) {
        Say(fold.said())
        Span(attrs = { classes("show") }) {
            Text(" · ")
            U(attrs = { classes("shows") }) { Say("fold.show") }
        }
    }
}
