// SPDX-License-Identifier: MIT
@file:JvmName("SiteDocumentFixtures")

package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import org.jetbrains.compose.web.dom.Meta
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

/** Renders a document with the default bar and a paragraph. */
public fun siteDocument(
    frame: Frame,
    title: String,
): String = siteDocument(frame, title) { SampleParagraph() }.render()

/** Renders a document with the name of the site as its title, with the words of [frame]. */
public fun page(frame: Frame): String = siteDocument(frame, frame.words().text("site.name"))

/** Renders a document with an extra element in its head. */
public fun withHead(
    frame: Frame,
    title: String,
): String =
    siteDocument(
        frame,
        title,
        head = {
            Meta {
                attr("name", "robots")
                attr("content", "noindex")
            }
        },
    ) { SampleParagraph() }.render()

/**
 * Renders the site bar of the page Find, with no field, and with content of the page at its end.
 */
public fun siteBarWithEnd(frame: Frame): String =
    render(frame.words()) { SiteBar(frame, find = false) { P { Text("English · Français") } } }

@Composable
private fun SampleParagraph() {
    P { Text("A < B & C") }
}
