// SPDX-License-Identifier: MIT
@file:JvmName("Fragments")

package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import org.jetbrains.compose.web.composeHtmlToString
import org.springframework.experimental.compose.servlet.ComposeHtml
import org.springframework.experimental.compose.servlet.composeHtmlFragment

/** Returns a fragment as HTML text for an event in a stream. */
public fun siteFragmentText(
    words: Words,
    content: @Composable () -> Unit,
): String =
    composeHtmlToString(hydratable = false) {
        CompositionLocalProvider(LocalWords provides words, content = content)
    }

/** Returns a fragment of a page, for example for an htmx swap. A controller returns it as the body of a response. */
public fun siteFragment(
    words: Words,
    content: @Composable () -> Unit,
): ComposeHtml =
    composeHtmlFragment {
        CompositionLocalProvider(LocalWords provides words, content = content)
    }
