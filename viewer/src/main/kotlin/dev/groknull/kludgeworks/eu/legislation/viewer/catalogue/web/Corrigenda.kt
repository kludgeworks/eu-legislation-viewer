// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HistoryPage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabelledBy
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul

@Composable
internal fun Corrigenda(corrigenda: List<HistoryPage.Corrigendum>) {
    Ul(attrs = {
        classes("corrigenda")
        ariaLabelledBy("corrigenda")
    }) {
        for (each in corrigenda) {
            Li(attrs = { classes("corrigendum") }) {
                Span(attrs = { classes("cited") }) { Text(each.cited()) }
                val journal = each.journal()
                if (journal != null) {
                    Text(" · ")
                    Say(Message.of("history.corrigenda.published").with("day", journal.published()))
                }
                Text(" · ")
                JournalLink(each.eurLex(), journal)
                if (each.places().isNotEmpty()) {
                    P(attrs = { classes("places") }) { Text(each.places().joinToString(", ")) }
                }
            }
        }
    }
}
