// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.attributes.FormMethod
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.action
import org.jetbrains.compose.web.attributes.method
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.AttrBuilderContext
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.Img
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Label
import org.jetbrains.compose.web.dom.Nav

/** The address of the page Find. The name of the viewer links to it, and its field sends to it. */
private const val FIND = "/"

/** The id of the field of the bar, which its label names. */
private const val BAR_FIELD = "site-find"

/**
 * Writes the site bar: the name of the viewer, which links to the page Find, the field of Find in
 * a compact form, the theme switch, and at its end the content that the page gives in [end]. The
 * page Find itself has no field in the bar ([find] false): its own field is the page.
 */
@Composable
public fun SiteBar(
    frame: Frame,
    attrs: AttrBuilderContext<HTMLElement>? = null,
    find: Boolean = true,
    end: @Composable () -> Unit = {},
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
        if (find) {
            BarFind()
        }
        ThemeSwitch(frame.theme(), frame.here())
        end()
    }
}

@Composable
private fun SiteName(icon: String) {
    A(href = FIND, attrs = { classes("name") }) {
        Img(src = icon, alt = "") {
            attr("width", "20")
            attr("height", "20")
        }
        Say("site.name")
    }
}

/** Writes the field of Find in a compact form: the label is for a screen reader only. */
@Composable
private fun BarFind() {
    val label = said("find.label")
    Form(
        attrs = {
            classes("find")
            action(FIND)
            method(FormMethod.Get)
            role("search")
        },
    ) {
        Label(forId = BAR_FIELD, attrs = { classes("visually-hidden") }) { Say("find.label") }
        Input(InputType.Search) {
            id(BAR_FIELD)
            classes("field")
            attr("name", "q")
            attr("placeholder", label)
            attr("required", "")
        }
        Button(attrs = {
            classes("go")
            attr("type", "submit")
        }) { Say("find.button") }
    }
}
