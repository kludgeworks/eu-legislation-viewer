// SPDX-License-Identifier: MIT
@file:JvmName("Rendering")

package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import org.jetbrains.compose.web.composeHtmlToString

/**
 * Returns the HTML of [content] alone, as a fragment of the site writes it: with the words of the
 * viewer and with no marker of hydration. A fixture of a component calls this.
 */
public fun render(
    words: Words,
    content: @Composable () -> Unit,
): String =
    composeHtmlToString(hydratable = false) {
        CompositionLocalProvider(LocalWords provides words, content = content)
    }

/** Returns the HTML that the content of [section] writes: authored prose, with the [examples]. */
public fun prose(
    words: Words,
    section: ApiDocSection,
    examples: ApiExamples,
): String = render(words) { section.content(examples) }

/** Returns the HTML that [prose] writes: authored prose, with the [examples]. */
public fun prose(
    words: Words,
    prose: ApiDocProse,
    examples: ApiExamples,
): String = render(words) { prose.content(examples) }
