// SPDX-License-Identifier: MIT
@file:JvmName("OpenChangeView")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalExcerpt
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Alternatives
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** Writes what changed, when it applies and the wording on each side. */
@Composable
internal fun OpenChange(detail: ActDetail.Wording) {
    val opened = detail.opened
    val citation = cited(opened.citation())
    val attributed = opened.madeBy()
    val possible = opened.oneOf()
    val label = said("act.change.label")
    Section({
        classes("open-change")
        tabIndex(-1)
        attr("data-act-detail", "")
        ariaLabel(label)
    }) {
        ChangeSummary(opened, citation)
        Div({ classes("wording") }) {
            Div({ classes("wording-side") }) {
                P({ classes("side") }) { Say("act.change.before") }
                val before = opened.before()
                if (before == null) {
                    P { Say("act.change.no.text") }
                } else {
                    Excerpt(detail) { LegalExcerpt(before, detail.beforeImages) }
                }
            }
            Div({ classes("wording-side") }) {
                P({ classes("side") }) { Say("act.change.after") }
                val after = opened.after()
                if (after == null) {
                    P { Say("act.change.no.text") }
                } else {
                    Excerpt(detail) { LegalExcerpt(after, detail.afterImages) }
                }
            }
        }
        P({ classes("links") }) {
            detail.history?.let { provision ->
                val history = detail.address.copy(provision = provision, amendment = null)
                A(history.href(), { opens(history) }) {
                    Say(Message.of("act.history.of").with("provision", citation))
                }
            }
            for (reference in (attributed.ifEmpty { possible }).map { it.reference() }.distinct()) {
                A(reference.eurLex().toString()) {
                    Say(Message.of("act.change.eurlex").with("act", reference.cited()))
                }
            }
            CloseDetail(detail.address)
        }
    }
}

/** Marks the words of the act with the language of the act: the slot around them has the language of the viewer. */
@Composable
private fun Excerpt(
    detail: ActDetail.Wording,
    content: @Composable () -> Unit,
) {
    val language =
        detail.address.page
            .language()
            .iso()
    Div({ lang(language) }) { content() }
}

@Composable
private fun ChangeSummary(
    opened: ActPage.Wording,
    citation: String,
) {
    val attributed = opened.madeBy()
    val possible = opened.oneOf()
    if (attributed.isNotEmpty()) {
        P({ classes("summary") }) {
            for ((index, by) in attributed.withIndex()) {
                if (index > 0) Say("act.detail.separator")
                Say(
                    Message
                        .of("act.change.made")
                        .with("act", by.reference().cited())
                        .with("what", said(modificationKey(by.modification())))
                        .with("provision", citation),
                )
                Applies(by.applicability(), by.reference().cited())
            }
        }
    } else {
        val what = said(modificationKey(opened.modificationWithoutAnAct()))
        P({ classes("summary") }) {
            if (possible.isEmpty()) {
                Say(Message.of("act.change.unattributed").with("what", what).with("provision", citation))
            } else {
                Say(
                    Message
                        .of("act.change.possible")
                        .with("acts", Alternatives(possible.map { it.reference().cited() }))
                        .with("what", what)
                        .with("provision", citation),
                )
            }
        }
    }
}

@Composable
internal fun cited(citation: ActPage.Citation): String =
    when {
        citation.kind() == "title" -> {
            said("act.citation.title")
        }

        citation.number().isEmpty() -> {
            said("act.citation.provision")
        }

        citation.kind() == "point" -> {
            said(Message.of("act.citation.point").with("number", citation.number()))
        }

        citation.kind() == "paragraph" -> {
            said(Message.of("act.citation.paragraph").with("number", citation.number()))
        }

        citation.kind() == "subparagraph" -> {
            said(Message.of("act.citation.subparagraph").with("number", citation.number()))
        }

        else -> {
            citation.number()
        }
    }

/** Writes from when a change of the act cited as [reference] applies, or nothing if it is null. */
@Composable
internal fun Applies(
    applicability: Applicability?,
    reference: String,
) {
    when (applicability) {
        is Applicability.Applies -> {
            Application(applicability.applying(), applicability.clause(), reference)
        }

        is Applicability.Corrects -> {
            applicability.from()?.let { day ->
                Text(" ")
                Say(Message.of("act.change.corrects").with("day", day))
            }
        }

        null -> {}
    }
}

/** Writes the applicable day or the clause that sets it. */
@Composable
internal fun Application(
    applying: Applying?,
    provisions: List<ActDate.Provision> = emptyList(),
    reference: String? = null,
) {
    if (applying == null) return
    val clauses = provisions.map { it.cited() }.distinct()
    val citedClauses =
        if (reference != null && clauses.isNotEmpty()) {
            listOf(said(Message.of("act.change.clause").with("clauses", clauses).with("act", reference)))
        } else {
            clauses.ifEmpty {
                applying
                    .dates()
                    .flatMap { it.clause().provisions() }
                    .map { it.cited() }
                    .distinct()
            }
        }
    val statement =
        when (applying) {
            is Applying.From -> {
                Message.of("act.change.applies").with("day", applying.day())
            }

            is Applying.FromMoreThanOneDay -> {
                Message.of("act.change.applies.days").with("days", applying.starts().map { it.day() })
            }

            is Applying.InForce -> {
                Message.of("act.change.in.force").with("day", applying.day())
            }

            is Applying.SetBy -> {
                val words =
                    citedClauses.ifEmpty {
                        applying
                            .dates()
                            .map { it.clause().text() }
                            .filter { it.isNotBlank() }
                            .distinct()
                    }
                if (words.isEmpty()) return
                Message.of("act.applies.clause").with("clauses", words)
            }
        }
    Text(" ")
    Span({ classes("application") }) { Say(statement) }
    if (reference != null && clauses.isNotEmpty() && applying !is Applying.SetBy) {
        Say(Message.of("act.change.source").with("clause", citedClauses.single()))
    }
}

@Composable
internal fun CloseDetail(address: ActDetailAddress) {
    A(address.closed, { attr("data-act-detail-close", address.opener) }) { Say("act.detail.close") }
}

internal fun modificationKey(modification: Modification): String =
    when (modification) {
        Modification.INSERTED -> "act.modification.inserted"
        Modification.DELETED -> "act.modification.deleted"
        Modification.REPLACED -> "act.modification.replaced"
        Modification.RENUMBERED -> "act.modification.renumbered"
        Modification.AMENDED -> "act.modification.amended"
        Modification.CORRECTED -> "act.modification.corrected"
    }
