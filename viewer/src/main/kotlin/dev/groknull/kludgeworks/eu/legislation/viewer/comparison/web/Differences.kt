// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.ComparedView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenotePieces
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenoteView
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalElement
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.OnDeletedSide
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
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Sup
import org.jetbrains.compose.web.dom.Text

/** The kind of a difference that only the earlier text has. */
private const val DELETED = "deleted"

/**
 * Writes a provision that differs, as the Differences view and the Whole text view show it. It has
 * a number, its sidenote beside it ([Sidenote]) and its [occurrence] as it reads with its edits. It
 * has the class `corrected` when corrigenda alone made it. An annex inserted whole is a box that
 * shows its size and loads its outline or the annex itself when the reader asks ([AnnexFold]).
 */
@Composable
internal fun Difference(
    shown: DifferencesView.Shown,
    sidenote: SidenoteView?,
    pieces: SidenotePieces?,
    page: CompareAddress,
    occurrence: @Composable () -> Unit,
) {
    Section(attrs = {
        classes("difference")
        if (sidenote != null && sidenote.attribution().corrected()) classes("corrected")
        data("kind", shown.kind())
        id("difference-${shown.number()}")
    }) {
        Sup(attrs = { classes("difference-number") }) { Text(shown.number().toString()) }
        Sidenote(shown, sidenote, pieces, named = true)
        if (shown.annexInserted()) AnnexFold(shown, page) else occurrence()
    }
}

/**
 * Writes the Differences view of a comparison in its frame. Each provision that differs shows as it
 * reads, with its edits, its number and its sidenote. The occurrences before a difference that are
 * the same in both texts are in a fold: when the reader opens it, htmx loads them from
 * [occurrences], by eId. The opening of the occurrence that holds a difference shows as context.
 */
@Composable
internal fun Differences(
    view: ComparedView,
    occurrences: String,
) {
    val page = view.page()
    ComparedFrame(view, "differences") {
        Div(attrs = { classes("book", "legal-text", "legal-text-consolidated") }) {
            for (passage in view.differences().passages()) {
                when (passage) {
                    is DifferencesView.Fold -> Fold(passage, occurrences)
                    is DifferencesView.Lead -> Lead(passage)
                    is DifferencesView.Shown -> Shown(passage, view, page)
                }
            }
        }
    }
}

/** Writes a fold of occurrences that are the same in both texts; htmx loads them when it opens. */
@Composable
private fun Fold(
    fold: DifferencesView.Fold,
    occurrences: String,
) {
    Details(attrs = {
        classes("fold")
        hxGet(occurrences + "?" + fold.query())
        hxTrigger("toggle once")
        hxTarget("find .fold-text")
        hxSwap(Swap.InnerHtml)
    }) {
        Summary(attrs = { classes("fold-line") }) {
            Say(fold.said())
            Span(attrs = { classes("show") }) {
                Text(" · ")
                U(attrs = { classes("shows") }) { Say("fold.show") }
            }
        }
        Div(attrs = { classes("fold-text") }) {
            P(attrs = { classes("status") }) { Say("fold.loading") }
        }
    }
}

/** Writes the opening of the occurrence that holds a difference, as context. */
@Composable
private fun Lead(lead: DifferencesView.Lead) {
    Div(attrs = { classes("lead") }) { LegalElement(lead.occurrence()) }
}

/** Writes a difference with its sidenote; a deleted one with the earlier text's images. */
@Composable
private fun Shown(
    shown: DifferencesView.Shown,
    view: ComparedView,
    page: CompareAddress,
) {
    Difference(shown, view.sidenote(shown), view.pieces(), page) {
        val element = shown.folded(page)
        if (shown.kind() == DELETED) {
            OnDeletedSide { LegalElement(element) }
        } else {
            LegalElement(element)
        }
    }
}
