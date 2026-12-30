// SPDX-License-Identifier: MIT
@file:JvmName("AboutViews")

package dev.kludgeworks.eulaw.catalogue.web

import dev.kludgeworks.eulaw.catalogue.web.view.AboutPage
import dev.kludgeworks.eulaw.site.Frame
import dev.kludgeworks.eulaw.site.siteDocument
import org.springframework.experimental.compose.servlet.ComposeHtml

public fun about(
    frame: Frame,
    about: AboutPage,
): ComposeHtml =
    siteDocument(frame, title = frame.words().text("about.title")) {
        Handbook(about.contents()) { About(about) }
    }
