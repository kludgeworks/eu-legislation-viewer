// SPDX-License-Identifier: MIT
@file:OptIn(ExperimentalComposeWebSvgApi::class)

package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import kotlinx.browser.dom.svg.SVGElement
import org.jetbrains.compose.web.ExperimentalComposeWebSvgApi
import org.jetbrains.compose.web.attributes.FormMethod
import org.jetbrains.compose.web.attributes.action
import org.jetbrains.compose.web.attributes.method
import org.jetbrains.compose.web.attributes.name
import org.jetbrains.compose.web.attributes.value
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.ContentBuilder
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.HiddenInput
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.svg.Circle
import org.jetbrains.compose.web.svg.Path
import org.jetbrains.compose.web.svg.Rect
import org.jetbrains.compose.web.svg.Svg
import org.jetbrains.compose.web.svg.rx
import org.jetbrains.compose.web.svg.viewBox

/** Writes the theme form with the current choice and the address to return to. */
@Composable
public fun ThemeSwitch(
    theme: Theme,
    here: String,
) {
    val label = said("theme.label")
    ThemeSwitchElement {
        Form(attrs = {
            classes("theme-switch")
            method(FormMethod.Post)
            action("/theme")
            role("group")
            ariaLabel(label)
        }) {
            HiddenInput {
                name("back")
                value(here)
            }
            Text(" ")
            ThemeChoice(Theme.LIGHT, theme, "theme.light") {
                Circle(cx = 8, cy = 8, r = 3)
                Path("M8 1v2M8 13v2M1 8h2M13 8h2M3 3l1.4 1.4M11.6 11.6 13 13M3 13l1.4-1.4M11.6 4.4 13 3")
            }
            Text(" ")
            ThemeChoice(Theme.SYSTEM, theme, "theme.system") {
                Rect(x = 1.5, y = 2.5, width = 13, height = 9, attrs = { rx(1) })
                Path("M5.5 14.5h5M8 11.5v3")
            }
            Text(" ")
            ThemeChoice(Theme.DARK, theme, "theme.dark") {
                Path("M13.5 9.5A5.5 5.5 0 0 1 6.5 2.5a5.5 5.5 0 1 0 7 7z")
            }
        }
    }
}

// The viewBox uses the artwork's fixed 16 by 16 coordinate space.
@Suppress("MagicNumber")
@Composable
private fun ThemeChoice(
    choice: Theme,
    current: Theme,
    labelKey: String,
    icon: ContentBuilder<SVGElement>,
) {
    val label = said(labelKey)
    Button(attrs = {
        classes("choice")
        name("set")
        value(choice.code())
        title(label)
        ariaLabel(label)
        ariaPressed(choice == current)
    }) {
        Svg(
            attrs = {
                classes("icon")
                viewBox(0, 0, 16, 16)
                ariaHidden()
            },
            content = icon,
        )
    }
}
