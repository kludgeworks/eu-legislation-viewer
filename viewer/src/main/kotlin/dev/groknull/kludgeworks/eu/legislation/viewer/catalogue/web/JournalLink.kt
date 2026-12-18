// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaHidden
import org.jetbrains.compose.web.attributes.ARel
import org.jetbrains.compose.web.attributes.rel
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

@Composable
internal fun JournalLink(
    href: String,
    journal: Publication.Journal?,
) {
    A(
        href = href,
        attrs = {
            classes("journal-link")
            rel(ARel.External)
        },
    ) {
        if (journal == null) Say("journal.none") else Text(journal.reference())
        Span(attrs = { ariaHidden() }) { Text(" ↗") }
        Span(attrs = { classes("opens") }) {
            Text(" ")
            Say("journal.opens")
        }
    }
}
