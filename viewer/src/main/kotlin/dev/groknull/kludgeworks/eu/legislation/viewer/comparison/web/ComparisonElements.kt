// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import androidx.compose.runtime.Composable
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.AttrBuilderContext
import org.jetbrains.compose.web.dom.TagElement

/** Writes a `<shared-dates>` element: js/sidenotes.js fills its fold from a shared piece. */
@Composable
internal fun SharedDates(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("shared-dates", attrs) { content() }

/** Writes a `<made-by>` element: js/sidenotes.js sets its hover text from a shared piece. */
@Composable
internal fun MadeBy(
    attrs: AttrBuilderContext<HTMLElement>? = null,
    content: @Composable () -> Unit,
): Unit = TagElement<HTMLElement>("made-by", attrs) { content() }
