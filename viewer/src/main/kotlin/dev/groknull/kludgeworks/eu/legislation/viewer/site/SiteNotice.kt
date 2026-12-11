// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.Aside
import org.jetbrains.compose.web.dom.AttrBuilderContext
import org.jetbrains.compose.web.dom.B
import org.jetbrains.compose.web.dom.Span

/** Writes the notice about the legal effect of the text. */
@Composable
public fun SiteNotice(attrs: AttrBuilderContext<HTMLElement>? = null) {
    val label = said("site.notice.label")
    Aside(
        attrs = {
            classes("site-notice")
            ariaLabel(label)
            role("note")
            attrs?.invoke(this)
        },
    ) {
        B(attrs = { classes("status") }) { Say("site.notice.status") }
        Span { Say("site.notice.words") }
    }
}
