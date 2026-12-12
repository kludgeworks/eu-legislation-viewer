// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import org.jetbrains.compose.web.attributes.ARel
import org.jetbrains.compose.web.attributes.rel
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Code
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/**
 * The words of the viewer in the language of the reader. Only the entry point of a document or of a
 * fragment provides them. They do not change in a render, so the local is static.
 */
public val LocalWords =
    staticCompositionLocalOf<Words> { error("No words: render in a document or in a fragment of the site") }

/** Writes the message as HTML. */
@Composable
public fun Say(message: Message) {
    SayParts(LocalWords.current.parts(message))
}

/** Writes the message for the key as HTML. */
@Composable
public fun Say(key: String) {
    Say(Message.of(key))
}

/** Returns the message as plain text for an attribute. */
@Composable
@ReadOnlyComposable
public fun said(message: Message): String = LocalWords.current.text(message)

/** Returns the message for the key as plain text for an attribute. */
@Composable
@ReadOnlyComposable
public fun said(key: String): String = LocalWords.current.text(key)

@Composable
private fun SayParts(parts: List<Words.Part>) {
    for (part in parts) {
        when (part) {
            is Words.Part.Said -> {
                Text(part.text())
            }

            is Words.Part.Data -> {
                Text(part.text())
            }

            is Words.Part.Coded -> {
                Code { Text(part.text()) }
            }

            is Words.Part.Linked -> {
                A(
                    href = part.href(),
                    attrs = {
                        part.title()?.let { title(it) }
                        if (part.external()) rel(ARel.External)
                    },
                ) {
                    SayParts(part.label())
                    part.opens()?.let { opens ->
                        Span(attrs = { ariaHidden() }) { Text(" ↗") }
                        if (opens.isNotEmpty()) {
                            Span(attrs = { classes("visually-hidden") }) {
                                Text(" ")
                                SayParts(opens)
                            }
                        }
                    }
                }
            }
        }
    }
}
