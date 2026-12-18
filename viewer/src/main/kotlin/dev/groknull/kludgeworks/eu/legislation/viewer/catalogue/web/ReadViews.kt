// SPDX-License-Identifier: MIT
@file:JvmName("ReadViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ProvisionView
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ReadPage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteDocument
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteFragmentText
import org.springframework.experimental.compose.servlet.ComposeHtml

public fun read(
    frame: Frame,
    page: ReadPage,
): ComposeHtml {
    val title = frame.words().text(page.title())
    return when (page) {
        is ReadPage.Preparing -> preparingDocument(frame, title, page.masthead(), page.preparing())
        is ReadPage.Prepared -> siteDocument(frame, title) { Read(page) }
    }
}

public fun provision(
    words: Words,
    provision: ProvisionView,
): String = siteFragmentText(words) { Provision(provision) }
