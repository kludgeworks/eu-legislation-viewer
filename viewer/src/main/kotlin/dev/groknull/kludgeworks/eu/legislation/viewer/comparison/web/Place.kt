// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalElement
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.OnDeletedSide
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import dev.groknull.kludgeworks.eu.legislation.viewer.site.role
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Span
import java.time.LocalDate

/** The kind of a difference that only the later text has. */
private const val INSERTED = "inserted"

/** The kind of a difference that only the earlier text has. */
private const val DELETED = "deleted"

/**
 * Writes the differences at one place of a comparison: the wording of one change of an amending
 * act. The page of an amending act loads it under the provision. Each difference shows as it
 * reads, with the inserted and the deleted words shown, as in the Differences view. It has no
 * sidenote, because the page says the act and the state. An annex inserted whole is a box that
 * shows its size ([AnnexFold]). If the place is the same in both texts, a line says so. A chapter
 * that an annex keeps flat has only its heading. For it, the fragment shows the differences in its
 * points and its attachments that the text tags with the act, and a line says so ([lead]).
 */
@Composable
internal fun Place(
    shown: List<DifferencesView.Shown>,
    page: CompareAddress,
    lead: Message?,
) {
    if (shown.isEmpty()) {
        P(attrs = { classes("hint") }) { Say("place.same") }
        return
    }
    if (lead != null) {
        P(attrs = { classes("hint") }) { Say(lead) }
    }
    Div(attrs = { classes("book", "legal-text", "legal-text-consolidated") }) {
        for (each in shown) {
            Div(attrs = { classes("place-difference", "difference-${each.kind()}") }) {
                if (each.annexInserted()) {
                    AnnexFold(each, page)
                } else {
                    Occurrence(each, page)
                }
            }
        }
    }
}

/**
 * Writes the wording of one provision on the two days of a comparison, side by side. The Compare
 * page of one provision loads it. The column heads name the two days. Each difference at the
 * provision is a row, as in the Synopsis: words that it lost are struck through under the earlier
 * day, and words that it gained are underlined under the later day. Where a text does not have the
 * provision, the cell says so. An annex inserted whole is a box that shows its size ([AnnexFold]).
 * If the provision is the same in both texts, a line says so.
 */
@Composable
internal fun Sides(
    shown: List<DifferencesView.Shown>,
    page: CompareAddress,
) {
    if (shown.isEmpty()) {
        P(attrs = { classes("hint") }) { Say("sides.same") }
        return
    }
    val label = said("sides.label")
    Div(attrs = {
        classes("ledger", "legal-text", "legal-text-consolidated")
        data("columns", "two")
        role("table")
        ariaLabel(label)
    }) {
        Div(attrs = {
            classes("ledger-head")
            role("row")
        }) {
            SideHead(page.earlier())
            SideHead(page.later())
        }
        for (each in shown) {
            SideRow(each, page)
        }
    }
}

/** Writes the head of the column of one day. */
@Composable
private fun SideHead(day: LocalDate) {
    Div(attrs = {
        classes("column")
        role("columnheader")
    }) {
        Say("sides.on")
        Span(attrs = { classes("day") }) { Say(Message.of("date.plain").with("day", day)) }
    }
}

/** Writes the row of one difference: the earlier wording, then the later wording. */
@Composable
private fun SideRow(
    each: DifferencesView.Shown,
    page: CompareAddress,
) {
    Div(attrs = {
        classes("ledger-row")
        data("kind", each.kind())
        role("row")
    }) {
        Div(attrs = {
            classes("from", "cell")
            role("cell")
        }) {
            if (each.kind() == INSERTED) Absent() else Occurrence(each, page)
        }
        Div(attrs = {
            classes("to", "cell")
            role("cell")
        }) {
            when {
                each.kind() == DELETED -> Absent()
                each.annexInserted() -> AnnexFold(each, page)
                else -> Occurrence(each, page)
            }
        }
    }
}

/** Writes the line that says a text does not have the provision. */
@Composable
private fun Absent() {
    P(attrs = { classes("absent") }) { Say("difference.absent") }
}

/** Writes the occurrence of a difference as it reads; a deleted one with the earlier text's images. */
@Composable
private fun Occurrence(
    each: DifferencesView.Shown,
    page: CompareAddress,
) {
    val element = each.folded(page)
    if (each.kind() == DELETED) {
        OnDeletedSide { LegalElement(element) }
    } else {
        LegalElement(element)
    }
}
