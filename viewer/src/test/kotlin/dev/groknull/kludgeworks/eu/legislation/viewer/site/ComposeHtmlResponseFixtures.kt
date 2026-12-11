// SPDX-License-Identifier: MIT
@file:JvmName("ComposeHtmlResponseFixtures")

package dev.groknull.kludgeworks.eu.legislation.viewer.site

import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text
import org.springframework.experimental.compose.servlet.ComposeHtml
import java.util.concurrent.atomic.AtomicInteger

/** Test-only fixture: a fragment with a word of the viewer as its heading, and [message]. */
public fun headed(
    words: Words,
    message: String,
): ComposeHtml =
    siteFragment(words) {
        H1 { Text(LocalWords.current.text("about.heading")) }
        P { Text(message) }
    }

/** Test-only fixture: a fragment that adds one to [renders] each time it is rendered. */
public fun counted(
    words: Words,
    renders: AtomicInteger,
): ComposeHtml =
    siteFragment(words) {
        renders.incrementAndGet()
        P { Text("Counted") }
    }
