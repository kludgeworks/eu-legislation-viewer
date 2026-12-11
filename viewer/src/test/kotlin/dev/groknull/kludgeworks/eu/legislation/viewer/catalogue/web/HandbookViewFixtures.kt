// SPDX-License-Identifier: MIT
@file:JvmName("HandbookViewFixtures")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AboutView
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ApiDocsView
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HandbookContents
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection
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

/** Renders the documentation of the API with the catalogue's resources and problem types. */
public fun apiDocsPage(
    frame: Frame,
    view: ApiDocsView,
): String =
    apiDocs(
        frame,
        view,
        apiDocSections.filter { it.kind == ApiDocSection.Kind.RESOURCE },
        apiDocSections.filter { it.kind == ApiDocSection.Kind.PROBLEM },
    ).render()
