// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.DDescription
import org.jetbrains.compose.web.dom.DList
import org.jetbrains.compose.web.dom.DTerm
import org.jetbrains.compose.web.dom.H4
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

/**
 * Writes the resource "Root" of the documentation of the API: its members, its links and its
 * examples.
 */
@Composable
internal fun RootSection(examples: ApiExamples) {
    P {
        Text("The start of the API, ")
        Mono("/api")
        Text(". It has only links.")
    }
    H4({ classes("aspect") }) { Text("Links") }
    RootLinks()
    P { Text("For example, find an act by its CELEX number:") }
    ApiExampleCard(examples.of("act/lookup"))
}

/** Writes the links of the root, each with what it means. */
@Composable
private fun RootLinks() {
    DList({ classes("api-members") }) {
        DTerm({ classes("name") }) { Text("av:act") }
        DDescription({ classes("meaning") }) {
            Text("An ")
            A("#act") { Text("act") }
            Text(", by its CELEX number. A template with one variable, ")
            Mono("celex")
            Text(". For example, ")
            Mono("32015R1998")
            Text(" or ")
            Mono("12016E/TXT")
            Text(".")
        }
        DTerm({
            classes("name")
            id("act-by-celex")
        }) { Text("av:act-by-celex") }
        DDescription({ classes("meaning") }) {
            Text("Finds an act by a CELEX number, in the query parameter ")
            Mono("celex")
            Text(
                ". The answer redirects to the act. The CELEX number of a consolidated version" +
                    " redirects to that version. For example, ",
            )
            Mono("02015R1998-20260322")
            Text(".")
        }
        DTerm({
            classes("name")
            id("act-by-eli")
        }) { Text("av:act-by-eli") }
        DDescription({ classes("meaning") }) {
            Text("Finds an act by its ELI, in the query parameter ")
            Mono("eli")
            Text(". For example, ")
            Mono("reg_impl/2015/1998")
            Text(". The answer redirects to the act.")
        }
        DTerm({ classes("name") }) { Text("av:search") }
        DDescription({ classes("meaning") }) {
            Text("Finds acts by the words of their title: a ")
            A("#search") { Text("search") }
            Text(". A template with the query parameters ")
            Mono("q")
            Text(", ")
            Mono("type")
            Text(" and ")
            Mono("page")
            Text(".")
        }
        DTerm({ classes("name") }) { Text("service-doc") }
        DDescription({ classes("meaning") }) { Text("This page.") }
    }
}
