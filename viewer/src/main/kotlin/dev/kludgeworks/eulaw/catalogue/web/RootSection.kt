// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue.web

import androidx.compose.runtime.Composable
import dev.kludgeworks.eulaw.site.ApiAspect
import dev.kludgeworks.eulaw.site.ApiExampleCard
import dev.kludgeworks.eulaw.site.ApiExamples
import dev.kludgeworks.eulaw.site.ApiMember
import dev.kludgeworks.eulaw.site.ApiMembers
import dev.kludgeworks.eulaw.site.Prose
import org.jetbrains.compose.web.dom.P

/** Writes the links and example of the API root. */
@Composable
internal fun RootSection(examples: ApiExamples) {
    P { Prose("The start of the API, `/api`. It has only links.") }
    RootLinks()
    P { Prose("For example, find an act by its CELEX number:") }
    ApiExampleCard(examples.of("act/lookup"))
}

@Composable
private fun RootLinks() {
    ApiAspect("Links")
    ApiMembers {
        ApiMember("av:act") {
            Prose(
                """
                An [act](#act), by its CELEX number. A template with one variable, `celex`. For example, `32015R1998` or
                `12016E/TXT`.
                """,
            )
        }
        ApiMember("av:act-by-celex", id = "act-by-celex") {
            Prose(
                """
                Finds an act by a CELEX number, in the query parameter `celex`. The answer redirects to the act. The
                CELEX number of a consolidated version redirects to that version. For example, `02015R1998-20260322`.
                """,
            )
        }
        ApiMember("av:act-by-eli", id = "act-by-eli") {
            Prose(
                """
                Finds an act by its ELI, in the query parameter `eli`. For example, `reg_impl/2015/1998`. The answer
                redirects to the act.
                """,
            )
        }
        ApiMember("av:search") {
            Prose(
                """
                Finds acts by the words of their title: a [search](#search). A template with the query parameters `q`,
                `type` and `page`.
                """,
            )
        }
        ApiMember("service-doc") { Prose("This page.") }
    }
}
