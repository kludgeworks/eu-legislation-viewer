// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HandbookContents
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Say
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaLabel
import dev.groknull.kludgeworks.eu.legislation.viewer.site.said
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.Nav
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul

/** Lists the sections of the About page and the documentation of the API. */
@Composable
internal fun HandbookContents(contents: HandbookContents) {
    val label = said("handbook.contents")
    Nav({
        classes("handbook-contents")
        ariaLabel(label)
    }) {
        H2({ classes("group") }) { Say("about.heading") }
        Ul({ classes("list") }) {
            Entry(contents.about(), "what") { Say("about.what.heading") }
            Entry(contents.about(), "privacy") { Say("about.privacy.heading") }
            Entry(contents.about(), "build") { Say("about.build.heading") }
        }
        H2({ classes("group") }) { Say("api.heading") }
        Ul({ classes("list") }) {
            Entry(contents.docs(), "conventions") { Say("api.conventions") }
            Li({ classes("holder") }) {
                EntryLink(contents.docs(), "resources") { Say("api.resources") }
                Ul({ classes("list", "sub") }) {
                    contents.resources().forEach { Entry(contents.docs(), it.id()) { Text(it.title()) } }
                }
            }
            Li({ classes("holder") }) {
                EntryLink(contents.docs(), "problems") { Say("api.problems") }
                Ul({ classes("list", "sub", "terms") }) {
                    contents.problems().forEach { Entry(contents.docs(), it.name()) { Text(it.name()) } }
                }
            }
        }
    }
}

@Composable
private fun Entry(
    page: String,
    anchor: String,
    content: @Composable () -> Unit,
) {
    Li { EntryLink(page, anchor, content) }
}

@Composable
private fun EntryLink(
    page: String,
    anchor: String,
    content: @Composable () -> Unit,
) {
    A(href = "$page#$anchor", attrs = { classes("entry") }) { content() }
}
