// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import org.jetbrains.compose.web.attributes.FormMethod
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.action
import org.jetbrains.compose.web.attributes.method
import org.jetbrains.compose.web.attributes.name
import org.jetbrains.compose.web.attributes.placeholder
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.Img
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Label
import org.jetbrains.compose.web.dom.Nav
import org.jetbrains.compose.web.dom.Text

private const val FIND_FIELD = "find"

/** Writes the site bar, with what the page adds at its [end]. The home page supplies its own search form. */
@Composable
public fun SiteBar(
    frame: Frame,
    search: Boolean = true,
    end: @Composable () -> Unit = {},
) {
    val label = said("site.label")
    Nav(attrs = {
        classes("site-bar")
        ariaLabel(label)
    }) {
        A(href = "/", attrs = { classes("name") }) {
            Img(src = frame.assets().icons().svg(), alt = "") {
                attr("width", "20")
                attr("height", "20")
            }
            Say("site.name")
        }
        Text(" ")
        if (search) {
            frame.results()?.let { results ->
                A(href = results.href(), attrs = { classes("results") }) {
                    Say(Message.of("site.results").with("words", results.words()))
                }
                Text(" ")
            }
            BarSearch()
            Text(" ")
        }
        ThemeSwitch(frame.theme(), frame.here())
        end()
    }
}

@Composable
private fun BarSearch() {
    val hint = said("site.find.hint")
    Form(attrs = {
        classes("find")
        method(FormMethod.Get)
        action("/")
        role("search")
    }) {
        Label(forId = FIND_FIELD, attrs = { classes("label") }) { Say("site.find.label") }
        Text(" ")
        Input(InputType.Search) {
            id(FIND_FIELD)
            classes("box")
            name("q")
            placeholder(hint)
        }
    }
}
