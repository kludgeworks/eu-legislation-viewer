// SPDX-License-Identifier: MIT
@file:JvmName("ComposeHtmlFixture")

package dev.groknull.kludgeworks.eu.legislation.viewer.site

import org.jetbrains.compose.web.dom.B
import org.jetbrains.compose.web.dom.Body
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.Html
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text
import org.springframework.experimental.compose.servlet.composeDocument
import org.springframework.web.servlet.View

/** Test-only Java-callable factory used by ComposeHtmlTest to verify the SSR toolchain. */
public fun document(message: String): View =
    composeDocument {
        Html {
            Body {
                H1 { Text("Compose SSR test") }
                P { Text(message) }
            }
        }
    }

/** Test-only fixture: a composable that reads the words of the viewer, rendered alone. */
public fun heading(words: Words): String =
    render(words) {
        val heading = LocalWords.current.text("about.heading")
        B { Text(heading) }
        Text("!")
    }
