// SPDX-License-Identifier: MIT
@file:JvmName("CompareViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ComparePage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteDocument
import org.springframework.experimental.compose.servlet.ComposeHtml

public fun compare(
    frame: Frame,
    page: ComparePage,
): ComposeHtml {
    val title = frame.words().text(page.title())
    return when (page) {
        is ComparePage.Preparing -> preparingDocument(frame, title, page.masthead(), page.preparing())
        is ComparePage.Prepared -> siteDocument(frame, title) { Compare(page) }
    }
}
