// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.AttrBuilderContext
import org.jetbrains.compose.web.dom.TagElement

/** Writes an `<hx-partial>` element with its target and swap mode. */
@Composable
public fun HxPartial(
    target: String,
    swap: Swap,
    content: @Composable () -> Unit,
): Unit =
    TagElement<HTMLElement>(
        "hx-partial",
        {
            hxTarget(target)
            hxSwap(swap)
        },
    ) { content() }

/** Writes the `<theme-switch>` element around the theme form. */
@Composable
public fun ThemeSwitchElement(content: @Composable () -> Unit) {
    TagElement<HTMLElement>("theme-switch", null) { content() }
}

/** Writes a `<page-contents>` element. */
@Composable
public fun PageContents(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("page-contents", attrs) { content() }

@Composable
public fun DayPicker(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("day-picker", attrs) { content() }

@Composable
public fun ActOutline(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("act-outline", attrs) { content() }

@Composable
public fun ProvisionLinks(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("provision-links", attrs) { content() }
