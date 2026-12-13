// SPDX-License-Identifier: MIT
@file:JvmName("Site")

package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import org.springframework.experimental.compose.servlet.ComposeHtml
import org.springframework.experimental.compose.servlet.composeHtmlDocument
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

/** Returns a complete page with the words of the viewer in the language of [frame]. */
public fun siteDocument(
    frame: Frame,
    title: String,
    head: @Composable () -> Unit = {},
    bar: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
): ComposeHtml = siteDocument(frame, SiteTitle(title), head, bar, content)

/** Returns a complete page whose title can be in a different language from the viewer's words. */
public fun siteDocument(
    frame: Frame,
    title: SiteTitle,
    head: @Composable () -> Unit = {},
    bar: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
): ComposeHtml =
    composeHtmlDocument(hydratable = false) {
        CompositionLocalProvider(LocalWords provides frame.words()) {
            SiteDocument(frame, title, head, bar ?: { SiteBar(frame) }, content)
        }
    }
