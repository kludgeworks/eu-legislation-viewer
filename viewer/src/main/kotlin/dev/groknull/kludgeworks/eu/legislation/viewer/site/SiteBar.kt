// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.AttrBuilderContext
import org.jetbrains.compose.web.dom.Img
import org.jetbrains.compose.web.dom.Nav
import org.jetbrains.compose.web.dom.Span

/** Writes the site bar with the name of the viewer and the theme switch. */
@Composable
public fun SiteBar(
    frame: Frame,
    attrs: AttrBuilderContext<HTMLElement>? = null,
) {
    val label = said("site.label")
    Nav(
        attrs = {
            classes("site-bar")
            ariaLabel(label)
            attrs?.invoke(this)
        },
    ) {
        SiteName(frame.assets().icons().svg())
        ThemeSwitch(frame.theme(), frame.here())
    }
}

@Composable
private fun SiteName(icon: String) {
    Span(attrs = { classes("name") }) {
        Img(src = icon, alt = "") {
            attr("width", "20")
            attr("height", "20")
        }
        Say("site.name")
    }
}
