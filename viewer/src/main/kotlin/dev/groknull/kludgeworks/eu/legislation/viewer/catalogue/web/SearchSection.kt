// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

/** Writes the query parameters, members, links and example of a search. */
@Composable
internal fun SearchSection(examples: ApiExamples) {
    P {
        Text("One page of the acts that have given words in their title, the closest match first: ")
        Mono("/api/acts?q=aviation+security")
        Text(
            ". The search reads the titles in English. It finds regulations, directives and decisions." +
                " It gives the same acts as the Find an act box of the viewer gives for the same words." +
                " The query parameters are:",
        )
    }
    SearchQueryParameters()
    P {
        Text("To open an act by its CELEX number or its ELI, use ")
        A("#act-by-celex") { Text("av:act-by-celex") }
        Text(" or ")
        A("#act-by-eli") { Text("av:act-by-eli") }
        Text(".")
    }
    ApiAspect("Members")
    SearchMembers()
    ApiAspect("Links")
    ApiMembers {
        ApiMember("next") { Text("The page after. Not in the answer on the last page.") }
        ApiMember("prev") { Text("The page before. Not in the answer on the first page.") }
    }
    ApiExampleCard(examples.of("act/search"))
}

/** Writes the query parameters of a search. */
@Composable
private fun SearchQueryParameters() {
    ApiMembers {
        ApiMember("q") {
            Text(
                "The words. The search uses the first ten, without their punctuation." +
                    " If there are no words, the status is ",
            )
            Mono("400 Bad Request")
            Text(".")
        }
        ApiMember("type") {
            Text("The type of act: ")
            Mono("all")
            Text(", ")
            Mono("regulation")
            Text(", ")
            Mono("directive")
            Text(", ")
            Mono("decision")
            Text(" or ")
            Mono("amending")
            Text(". Without it, the search is for all types.")
        }
        ApiMember("page") {
            Text("The number of the page, from 1. Without it, the answer is the first page.")
        }
    }
}

/** Writes the members of a search result. */
@Composable
private fun SearchMembers() {
    ApiMembers {
        ApiMember("words") { Text("The words that the search used, in lower case.") }
        ApiMember("type") { Text("The type of act that the search is limited to.") }
        ApiMember("page, size") {
            Text("The number of the page, and the most acts that a page has.")
        }
        ApiMember("more") { Text("If there are more acts after this page.") }
        ApiMember("acts") {
            Text("The acts. Each has its ")
            Mono("celex")
            Text(", the path of its ")
            Mono("eli")
            Text(", its resource ")
            Mono("type")
            Text(", its ")
            Mono("title")
            Text(" in English, and ")
            Mono("inForce")
            Text(". Its ")
            Mono("amends")
            Text(" lists the acts that it amends, each with its ")
            Mono("celex")
            Text(" and its ")
            Mono("eli")
            Text(". The list is empty for an act that amends none. Follow ")
            Mono("av:act")
            Text(" of the ")
            A("#root") { Text("root") }
            Text(" with a ")
            Mono("celex")
            Text(" to get an ")
            A("#act") { Text("act") }
            Text(".")
        }
    }
}
