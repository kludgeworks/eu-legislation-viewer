// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.AttrBuilderContext
import org.jetbrains.compose.web.dom.TagElement

/** Writes a `<details>` element. */
@Composable
public fun Details(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("details", attrs) { content() }

/** Writes a `<summary>` element. */
@Composable
public fun Summary(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("summary", attrs) { content() }

/** Writes a `<figure>` element. */
@Composable
public fun Figure(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("figure", attrs) { content() }

/** Writes a `<figcaption>` element. */
@Composable
public fun Figcaption(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("figcaption", attrs) { content() }

/** Writes a `<time>` element. */
@Composable
public fun Time(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("time", attrs) { content() }

/** Writes a `<strong>` element. */
@Composable
public fun Strong(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("strong", attrs) { content() }

/** Writes a `<del>` element. */
@Composable
public fun Del(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("del", attrs) { content() }

/** Writes a `<u>` element. */
@Composable
public fun U(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("u", attrs) { content() }
