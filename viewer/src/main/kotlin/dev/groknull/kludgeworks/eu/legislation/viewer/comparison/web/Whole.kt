// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.ComparedView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.RowFoldLinks
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.WholeTextView
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBindings
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalElement
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalElementAsIs
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalTextScope
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.OnDeletedSide
import org.jetbrains.compose.web.dom.Div

/** The kind of a difference that changes a provision that both texts have. */
private const val CHANGED = "changed"

/**
 * Writes the Whole text view of a comparison in its frame. It shows every provision of the later
 * text as it reads. Each shown difference shows its edits in place, with its number and its
 * sidenote, where [text] places it: a changed provision has its own content with its edits, then
 * the occurrences in it as the later text has them; an inserted provision is one insertion; a
 * deleted provision stands before or after an occurrence, or at the end of the text. The legal
 * text has the [images] of the comparison.
 */
@Composable
internal fun Whole(
    view: ComparedView,
    text: WholeTextView,
    images: ImageBindings,
) {
    val instead =
        text.hooked().associateWith { eId ->
            val entry: @Composable (Element) -> Unit = { element -> Hooked(view, text, eId, element) }
            entry
        }
    ComparedFrame(view, "whole") {
        Div(attrs = { classes("book", "whole-text") }) {
            LegalTextScope(images, instead) {
                LegalElement(text.later())
                for (deleted in text.last()) Deletion(view, deleted)
            }
        }
    }
}

/**
 * Writes the occurrence [element] of the later text at [eId]: the deletions that stand before it,
 * the occurrence with the difference at it, and the deletions that stand after it.
 */
@Composable
private fun Hooked(
    view: ComparedView,
    text: WholeTextView,
    eId: String,
    element: Element,
) {
    for (deleted in text.before(eId)) Deletion(view, deleted)
    val shown = text.at(eId)
    if (shown == null) {
        LegalElementAsIs(element)
    } else {
        Difference(shown, view.sidenote(shown), view.pieces(), view.page()) {
            LegalElementAsIs(occurrence(view, shown))
        }
        if (shown.kind() == CHANGED) {
            for (inside in WholeTextView.inside(element)) LegalElement(inside)
        }
    }
    for (deleted in text.after(eId)) Deletion(view, deleted)
}

/** Writes a deleted provision as a difference, with the images of the earlier text. */
@Composable
private fun Deletion(
    view: ComparedView,
    deleted: DifferencesView.Shown,
) {
    Difference(deleted, view.sidenote(deleted), view.pieces(), view.page()) {
        OnDeletedSide { LegalElementAsIs(occurrence(view, deleted)) }
    }
}

/** Returns the occurrence of [shown] with the runs of its rows that are the same folded. */
private fun occurrence(
    view: ComparedView,
    shown: DifferencesView.Shown,
): Element = RowFoldLinks.of(shown.difference().shown(), shown.fragment(view.page()))
