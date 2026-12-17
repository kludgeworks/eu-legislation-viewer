// SPDX-License-Identifier: MIT
@file:JvmName("Fragments")

package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import org.jetbrains.compose.web.composeHtmlToString

/** Returns a fragment as HTML text for an event in a stream. */
public fun siteFragmentText(
    words: Words,
    content: @Composable () -> Unit,
): String =
    composeHtmlToString(hydratable = false) {
        CompositionLocalProvider(LocalWords provides words, content = content)
    }
