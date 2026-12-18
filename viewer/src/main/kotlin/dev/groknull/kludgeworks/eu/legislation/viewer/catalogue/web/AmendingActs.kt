// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HistoryPage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabelledBy
import dev.groknull.kludgeworks.eu.legislation.viewer.site.data
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Table
import org.jetbrains.compose.web.dom.Tbody
import org.jetbrains.compose.web.dom.Td
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Th
import org.jetbrains.compose.web.dom.Thead
import org.jetbrains.compose.web.dom.Tr

@Composable
internal fun AmendingActs(page: HistoryPage) {
    val between = page as? HistoryPage.BetweenTwoDays
    Section(attrs = { classes("amending-acts") }) {
        Div(attrs = { classes("head") }) {
            H2(attrs = {
                classes("title")
                id("amending")
            }) {
                Say(if (between == null) "history.acts.heading" else "history.acts.heading.between")
            }
            if (between != null) {
                A(href = between.showAll()) {
                    Say(Message.of("history.acts.all").with("count", page.all()))
                }
            }
        }
        if (page.rows().isEmpty()) {
            P(attrs = { classes("none") }) {
                Say(if (page.all() == 0) "history.acts.none" else "history.acts.none.between")
            }
        } else {
            AmendingActsTable(page)
        }
    }
}

@Composable
private fun AmendingActsTable(page: HistoryPage) {
    Table(attrs = {
        classes("acts")
        ariaLabelledBy("amending")
    }) {
        Thead {
            Tr {
                AmendingActsColumn { Say("history.acts.act") }
                AmendingActsColumn { Say(Message.of("history.acts.state").with("day", page.day())) }
                AmendingActsColumn { Say("history.acts.changes") }
            }
        }
        Tbody {
            for (row in page.rows()) {
                AmendingActRow(row)
            }
        }
    }
}

@Composable
private fun AmendingActsColumn(content: @Composable () -> Unit) {
    Th(attrs = {
        classes("column")
        attr("scope", "col")
    }) { content() }
}

@Composable
private fun AmendingActRow(row: HistoryPage.Row) {
    Tr {
        Th(attrs = {
            classes("cell", "act")
            attr("scope", "row")
        }) {
            Span(attrs = { classes("cited") }) { Text(row.act().cited()) }
            Text(" · ")
            JournalLink(row.act().eurLex().toString(), row.act().journal())
            val subject = row.subject()
            if (subject != null) {
                P(attrs = {
                    classes("subject")
                    row.subjectLanguage()?.let { lang(it) }
                }) { Text(subject) }
            }
        }
        Td(attrs = { classes("cell") }) {
            Span(attrs = {
                classes("stands")
                row.tone()?.let { data("tone", it) }
            }) { Say(row.state()) }
            P(attrs = { classes("dates") }) { Say(row.dates()) }
            val counts = row.counts()
            if (counts.isNotEmpty()) {
                P(attrs = { classes("dates", "counts") }) {
                    for ((index, count) in counts.withIndex()) {
                        if (index > 0) Text(" · ")
                        Say(count)
                    }
                }
            }
        }
        Td(attrs = { classes("cell", "changes") }) {
            A(href = row.href()) {
                Say(Message.of("history.acts.changes.count").with("count", row.changes()))
            }
        }
    }
}
