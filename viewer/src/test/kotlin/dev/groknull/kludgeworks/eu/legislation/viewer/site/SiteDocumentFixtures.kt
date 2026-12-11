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

/** Renders a document whose bar leaves out the search controls. */
public fun withoutSearch(
    frame: Frame,
    title: String,
): String = siteDocument(frame, title, bar = { SiteBar(frame, search = false) }) { SampleParagraph() }.render()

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

@Composable
private fun SampleParagraph() {
    P { Text("A < B & C") }
}
