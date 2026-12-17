// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import org.jetbrains.compose.web.dom.Aside
import org.jetbrains.compose.web.dom.B
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** Writes the notice about the legal effect of the text. */
@Composable
public fun SiteNotice() {
    val label = said("site.notice.label")
    Aside(attrs = {
        classes("site-notice")
        ariaLabel(label)
        role("note")
    }) {
        B(attrs = { classes("status") }) { Say("site.notice.status") }
        Text(" ")
        Span { Say("site.notice.words") }
    }
}
