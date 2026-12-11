// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.AttrBuilderContext
import org.jetbrains.compose.web.dom.Code
import org.jetbrains.compose.web.dom.Pre
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/**
 * Writes an example of the API as a card. First the request, then the body of the answer, its
 * headers and the request as a curl command. Each of the last three is a block that
 * `js/examples.js` makes into a tab. A status of 400 or more gets a warning.
 */
@Composable
public fun ApiExampleCard(
    example: ApiExample,
    attrs: AttrBuilderContext<HTMLElement>? = null,
) {
    Figure({
        classes("api-example")
        attrs?.invoke(this)
    }) {
        Figcaption({ classes("request") }) {
            Span({ classes("method") }) { Text(example.method()) }
            Text(" ")
            Span({ classes("path") }) { Text(example.path()) }
            Text(" ")
            Span({
                if (example.status() >= WARNING) classes("status", "warn") else classes("status")
            }) { Text("${example.status()} ${example.reason()}") }
        }
        example.body()?.let { body ->
            Pre({
                classes("panel")
                data("tab", "Response")
            }) { Code({ classes("language-json") }) { Text(body) } }
        }
        Pre({
            classes("panel")
            data("tab", "Headers")
        }) { Code({ classes("language-http") }) { Text(headers(example)) } }
        Pre({
            classes("panel")
            data("tab", "curl")
        }) { Code({ classes("language-bash", "command") }) { Text(example.curl()) } }
    }
}

/** The lowest status that is an error. */
private const val WARNING = 400

/** Returns the status line and the headers of the answer, each on a line of its own. */
private fun headers(example: ApiExample): String =
    buildString {
        append("HTTP/1.1 ${example.status()} ${example.reason()}\n")
        example.headers().forEach { append("${it.name()}: ${it.value()}\n") }
    }
