// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Prose
import org.jetbrains.compose.web.dom.P

/** Writes the query parameters, members, links and example of a search. */
@Composable
internal fun SearchSection(examples: ApiExamples) {
    P {
        Prose(
            """
            One page of the acts that have given words in their title, the closest match first:
            `/api/acts?q=aviation+security`. The search reads the titles in English. It finds regulations, directives
            and decisions. It gives the same acts as the Find an act box of the viewer gives for the same words. The
            query parameters are:
            """,
        )
    }
    SearchQueryParameters()
    P {
        Prose(
            """
            To open an act by its CELEX number or its ELI, use [av:act-by-celex](#act-by-celex) or
            [av:act-by-eli](#act-by-eli).
            """,
        )
    }
    SearchMembers()
    SearchLinks()
    ApiExampleCard(examples.of("act/search"))
}

@Composable
private fun SearchQueryParameters() {
    ApiMembers {
        ApiMember("q") {
            Prose(
                """
                The words. The search uses the first ten, without their punctuation. If there are no words, the status
                is `400 Bad Request`.
                """,
            )
        }
        ApiMember("type") {
            Prose(
                """
                The type of act: `all`, `regulation`, `directive`, `decision` or `amending`. Without it, the search is
                for all types.
                """,
            )
        }
        ApiMember("page") {
            Prose("The number of the page, from 1. Without it, the answer is the first page.")
        }
    }
}

@Composable
private fun SearchMembers() {
    ApiAspect("Members")
    ApiMembers {
        ApiMember("words") { Prose("The words that the search used, in lower case.") }
        ApiMember("type") { Prose("The type of act that the search is limited to.") }
        ApiMember("page, size") {
            Prose("The number of the page, and the most acts that a page has.")
        }
        ApiMember("more") { Prose("If there are more acts after this page.") }
        ApiMember("acts") {
            Prose(
                """
                The acts. Each has its `celex`, the path of its `eli`, its resource `type`, its `title` in English, and
                `inForce`. Its `amends` lists the acts that it amends, each with its `celex` and its `eli`. The list is
                empty for an act that amends none. Follow `av:act` of the [root](#root) with a `celex` to get an
                [act](#act).
                """,
            )
        }
    }
}

@Composable
private fun SearchLinks() {
    ApiAspect("Links")
    ApiMembers {
        ApiMember("next") { Prose("The page after. Not in the answer on the last page.") }
        ApiMember("prev") { Prose("The page before. Not in the answer on the first page.") }
    }
}
