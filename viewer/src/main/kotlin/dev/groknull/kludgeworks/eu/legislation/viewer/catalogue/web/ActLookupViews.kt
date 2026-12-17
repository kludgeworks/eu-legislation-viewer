// SPDX-License-Identifier: MIT
@file:JvmName("ActLookupViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ActLookupPage
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
import dev.groknull.kludgeworks.eu.legislation.viewer.site.HxPartial
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Noscript
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Swap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteDocument
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteFragmentText
import org.jetbrains.compose.web.dom.Meta
import org.springframework.experimental.compose.servlet.ComposeHtml

public fun actLookup(
    frame: Frame,
    lookup: ActLookupPage,
): ComposeHtml =
    siteDocument(
        frame,
        title = frame.words().text(lookup.title()),
        head = {
            Noscript {
                Meta {
                    attr("http-equiv", "refresh")
                    attr("content", "5")
                }
            }
        },
    ) { ActLookup(lookup) }

public fun noSuchAct(
    frame: Frame,
    eli: String,
): ComposeHtml = siteDocument(frame, title = frame.words().text(ActLookupPage.missing(eli))) { NoSuchAct(eli) }

public fun actLookupEnded(
    words: Words,
    lookup: ActLookupPage,
    missing: Boolean,
): String =
    siteFragmentText(words) {
        HxPartial("#act-lookup", Swap.OuterHtml) {
            if (missing) NoSuchActPanel(lookup.eli()) else Unanswered(lookup.unanswered())
        }
    }
