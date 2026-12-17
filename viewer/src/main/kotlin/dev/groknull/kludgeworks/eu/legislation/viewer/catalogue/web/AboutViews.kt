// SPDX-License-Identifier: MIT
@file:JvmName("AboutViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AboutPage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteDocument
import org.springframework.experimental.compose.servlet.ComposeHtml

public fun about(
    frame: Frame,
    about: AboutPage,
): ComposeHtml =
    siteDocument(frame, title = frame.words().text("about.title")) {
        Handbook(about.contents()) { About(about) }
    }
