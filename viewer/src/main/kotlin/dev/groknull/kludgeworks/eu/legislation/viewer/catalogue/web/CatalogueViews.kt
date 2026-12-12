// SPDX-License-Identifier: MIT
@file:JvmName("CatalogueViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AboutView
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ApiDocsView
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.FindView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
import dev.groknull.kludgeworks.eu.legislation.viewer.site.SiteBar
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteDocument
import org.springframework.experimental.compose.servlet.ComposeHtml

/** Returns the About page, in the frame of the request. */
public fun about(
    frame: Frame,
    view: AboutView,
): ComposeHtml = siteDocument(frame, frame.words().text("about.title")) { About(view) }

/**
 * Returns the documentation of the API, in the frame of the request, with the [resources] and the
 * [problems] of all modules in their order.
 */
public fun apiDocs(
    frame: Frame,
    view: ApiDocsView,
    resources: List<ApiDocSection>,
    problems: List<ApiDocSection>,
): ComposeHtml = siteDocument(frame, frame.words().text("api.title")) { ApiDocs(view, resources, problems) }

/** Returns the page Find, in the frame of the request. Its bar has no field: the page is the field. */
public fun find(
    frame: Frame,
    view: FindView,
): ComposeHtml =
    siteDocument(frame, frame.words().text("find.title"), bar = { SiteBar(frame, find = false) }) {
        Find(view)
    }
