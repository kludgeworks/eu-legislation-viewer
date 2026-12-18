// SPDX-License-Identifier: MIT
@file:JvmName("HistoryViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AmendingPage
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HistoryPage
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.MastheadView
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteDocument
import org.springframework.experimental.compose.servlet.ComposeHtml

public fun history(
    frame: Frame,
    masthead: MastheadView,
    page: HistoryPage,
): ComposeHtml =
    siteDocument(frame, title = frame.words().text(page.title())) {
        History(masthead, page)
    }

public fun amending(
    frame: Frame,
    masthead: MastheadView,
    page: AmendingPage,
): ComposeHtml =
    siteDocument(frame, title = frame.words().text(page.title())) {
        Amending(masthead, page)
    }
