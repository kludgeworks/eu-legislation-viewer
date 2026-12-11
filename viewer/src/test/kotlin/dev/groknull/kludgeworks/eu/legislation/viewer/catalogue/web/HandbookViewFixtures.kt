// SPDX-License-Identifier: MIT
@file:JvmName("HandbookViewFixtures")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AboutView
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HandbookContents
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteDocument
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

/** Renders the contents beside a page of reference alone. */
public fun handbookContents(
    words: Words,
    contents: HandbookContents,
): String = render(words) { HandbookContents(contents) }

/** Renders a document with the frame of a handbook around a paragraph. */
public fun handbook(
    frame: Frame,
    title: String,
    contents: HandbookContents,
): String =
    siteDocument(frame, title) {
        Handbook(contents) { P { Text("A < B & C") } }
    }.render()

/** Renders the About page. */
public fun aboutPage(
    frame: Frame,
    view: AboutView,
): String = about(frame, view).render()
