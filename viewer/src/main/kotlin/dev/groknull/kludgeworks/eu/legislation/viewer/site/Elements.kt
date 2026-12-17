// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.AttrBuilderContext
import org.jetbrains.compose.web.dom.TagElement

/** Writes a `<template>` element. */
@Composable
public fun Template(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("template", attrs) { content() }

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

/** Writes a `<noscript>` element. */
@Composable
public fun Noscript(content: @Composable () -> Unit): Unit = TagElement<HTMLElement>("noscript", null) { content() }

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
