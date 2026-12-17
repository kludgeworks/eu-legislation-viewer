// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import kotlinx.browser.dom.HTMLElement
import org.jetbrains.compose.web.dom.Code
import org.jetbrains.compose.web.dom.Pre
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.TagElement
import org.jetbrains.compose.web.dom.Text

private const val FIRST_ERROR_STATUS = 400

/** Writes a recorded request and its response as a card for the example tabs. */
@Composable
public fun ApiExampleCard(example: ApiExample) {
    val status = "${example.status()} ${example.reason()}"
    TagElement<HTMLElement>("figure", { classes("api-example") }) {
        TagElement<HTMLElement>("figcaption", { classes("request") }) {
            Span({ classes("method") }) { Text(example.method()) }
            Text(" ")
            Span({ classes("path") }) { Text(example.path()) }
            Text(" ")
            Span({
                classes("status")
                if (example.status() >= FIRST_ERROR_STATUS) classes("warn")
            }) { Text(status) }
        }
        example.body()?.let { body ->
            Pre({
                classes("panel")
                attr("data-tab", "Response")
            }) { Code({ classes("language-json") }) { Text(body) } }
        }
        Pre({
            classes("panel")
            attr("data-tab", "Headers")
        }) {
            Code({ classes("language-http") }) {
                Text(
                    buildString {
                        append("HTTP/1.1 $status\n")
                        example.headers().forEach { header ->
                            append("${header.name()}: ${header.value()}\n")
                        }
                    },
                )
            }
        }
        Pre({
            classes("panel")
            attr("data-tab", "curl")
        }) { Code({ classes("language-bash", "command") }) { Text(example.curl()) } }
    }
}
