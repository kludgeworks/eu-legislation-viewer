// SPDX-License-Identifier: MIT
@file:JvmName("CatalogueViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AboutView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteDocument
import org.springframework.experimental.compose.servlet.ComposeHtml

/** Returns the About page, in the frame of the request. */
public fun about(
    frame: Frame,
    view: AboutView,
): ComposeHtml = siteDocument(frame, frame.words().text("about.title")) { About(view) }
