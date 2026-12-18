// SPDX-License-Identifier: MIT
@file:JvmName("Rendering")

package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable

/** Renders a component with the words of the viewer. */
public fun render(
    words: Words,
    content: @Composable () -> Unit,
): String = siteFragmentText(words, content)

/** Returns the HTML that [Say] writes for [message] with [words]. */
public fun said(
    words: Words,
    message: Message,
): String = render(words) { Say(message) }
