// SPDX-License-Identifier: MIT
@file:JvmName("WordsFixtures")

package dev.groknull.kludgeworks.eu.legislation.viewer.site

import org.jetbrains.compose.web.dom.Span

/** Writes the message as an HTML fragment. */
public fun say(
    words: Words,
    message: Message,
): String = render(words) { Say(message) }

/** Writes the message in the title of a span. */
public fun said(
    words: Words,
    message: Message,
): String =
    render(words) {
        val hover = said(message)
        Span(attrs = { title(hover) })
    }
