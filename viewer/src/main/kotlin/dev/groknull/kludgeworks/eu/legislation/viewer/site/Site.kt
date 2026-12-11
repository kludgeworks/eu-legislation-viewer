// SPDX-License-Identifier: MIT
@file:JvmName("Site")

package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import org.springframework.experimental.compose.servlet.ComposeHtml
import org.springframework.experimental.compose.servlet.composeHtmlFragment

/**
 * Returns a fragment of a page, for example for an htmx swap, with the words of the viewer in
 * [words]. A controller returns it as the body of a response.
 */
public fun siteFragment(
    words: Words,
    content: @Composable () -> Unit,
): ComposeHtml =
    composeHtmlFragment {
        CompositionLocalProvider(LocalWords provides words, content = content)
    }
