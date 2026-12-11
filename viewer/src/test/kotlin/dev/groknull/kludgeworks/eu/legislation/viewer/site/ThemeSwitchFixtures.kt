// SPDX-License-Identifier: MIT
@file:JvmName("ThemeSwitchFixtures")

package dev.groknull.kludgeworks.eu.legislation.viewer.site

/** Renders the theme switch as an HTML fragment in the given language. */
public fun themeSwitch(
    words: Words,
    theme: Theme,
    here: String,
): String = render(words) { ThemeSwitch(theme, here) }
