// SPDX-License-Identifier: MIT
@file:JvmName("HomeViews")

package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HomePage
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.Unanswered
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
import dev.groknull.kludgeworks.eu.legislation.viewer.site.HxPartial
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Noscript
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Swap
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteDocument
import dev.groknull.kludgeworks.eu.legislation.viewer.site.siteFragmentText
import org.jetbrains.compose.web.dom.Meta
import org.springframework.experimental.compose.servlet.ComposeHtml

public fun home(
    frame: Frame,
    home: HomePage,
): ComposeHtml =
    siteDocument(frame, title = frame.words().text(home.title()), search = false, head = {
        if (home is HomePage.LookingUp) {
            Noscript {
                Meta {
                    attr("http-equiv", "refresh")
                    attr("content", "0;url=${home.href()}")
                }
            }
        }
    }) { Home(home) }

public fun lookupEnded(
    words: Words,
    unanswered: Unanswered,
    none: Message?,
): String =
    siteFragmentText(words) {
        HxPartial("#looking", Swap.OuterHtml) {
            if (none != null) NoResults(none) else Unanswered(unanswered)
        }
    }
