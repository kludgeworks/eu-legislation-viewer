// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.attributes.FormMethod
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.action
import org.jetbrains.compose.web.attributes.method
import org.jetbrains.compose.web.attributes.name
import org.jetbrains.compose.web.attributes.placeholder
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.AttrBuilderContext
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.Img
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Label
import org.jetbrains.compose.web.dom.Nav

/** Writes the site bar with the theme switch and, optionally, the search controls. */
@Composable
public fun SiteBar(
    frame: Frame,
    search: Boolean = true,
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
        if (search) {
            frame.results()?.let { ResultsLink(it.href(), it.words()) }
            SiteSearch()
        }
        ThemeSwitch(frame.theme(), frame.here())
    }
}

@Composable
private fun SiteName(icon: String) {
    A(href = "/", attrs = { classes("name") }) {
        Img(src = icon, alt = "") {
            attr("width", "20")
            attr("height", "20")
        }
        Say("site.name")
    }
}

@Composable
private fun ResultsLink(
    href: String,
    words: String,
) {
    A(href = href, attrs = { classes("results") }) {
        Say(Message.of("site.results").with("words", words))
    }
}

@Composable
private fun SiteSearch() {
    val hint = said("site.find.hint")
    Form(
        attrs = {
            classes("find")
            method(FormMethod.Get)
            action("/")
            role("search")
        },
    ) {
        Label(forId = "find", attrs = { classes("label") }) {
            Say("site.find.label")
        }
        Input(InputType.Search) {
            id("find")
            classes("box")
            name("q")
            placeholder(hint)
        }
    }
}
