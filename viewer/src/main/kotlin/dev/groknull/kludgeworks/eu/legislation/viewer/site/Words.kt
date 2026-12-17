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

/** The words provided by the document or fragment for this render. */
public val LocalWords =
    staticCompositionLocalOf<Words> { error("Render the message in a document or fragment with words") }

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
            is Words.Part.Said -> Text(part.text())
            is Words.Part.Data -> Text(part.text())
            is Words.Part.Coded -> Code { Text(part.text()) }
            is Words.Part.Linked -> MessageLink(part)
        }
    }
}

@Composable
private fun MessageLink(link: Words.Part.Linked) {
    val opens = link.opens()
    A(
        href = link.href(),
        attrs = {
            link.title()?.let { title(it) }
            if (opens != null) rel(ARel.External)
        },
    ) {
        SayParts(link.label())
        if (opens != null) {
            Span(attrs = { ariaHidden() }) { Text(" ↗") }
            Span(attrs = { classes("visually-hidden") }) {
                Text(" ")
                SayParts(opens)
            }
        }
    }
}
