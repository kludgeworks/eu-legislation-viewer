// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocProse
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

/** The first paragraph of the documentation of the API: what the API gives, and where it starts. */
internal val apiDocLead: ApiDocProse = ApiDocProse { Lead() }

/** The paragraph at the start of the resources: what the examples are. */
internal val apiDocExamplesNote: ApiDocProse = ApiDocProse { ExamplesNote() }

@Composable
private fun Lead() {
    P({ classes("lead") }) {
        Text(
            "The API gives the text of an EU act on a day that you choose, its versions, and the" +
                " changes between two days, provision by provision. It is free and needs no key." +
                " It starts at ",
        )
        A("/api") { Mono("/api") }
        Text(".")
    }
}

@Composable
private fun ExamplesNote() {
    P { Text("The examples are answers that the API gave, for the act 2015/1998.") }
}
