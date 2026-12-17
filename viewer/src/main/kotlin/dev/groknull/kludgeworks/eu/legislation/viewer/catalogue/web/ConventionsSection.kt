// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import dev.groknull.kludgeworks.eu.legislation.viewer.site.MonoLink
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ariaHidden
import org.jetbrains.compose.web.attributes.ARel
import org.jetbrains.compose.web.attributes.rel
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.DDescription
import org.jetbrains.compose.web.dom.DList
import org.jetbrains.compose.web.dom.DTerm
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

private const val IANA = "https://www.iana.org/assignments/link-relations/link-relations.xhtml"

@Composable
internal fun ApiLead() {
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
internal fun ResourcesLead() {
    P { Text("The examples are answers that the API gave, for the act 2015/1998.") }
}

@Composable
internal fun Conventions(examples: ApiExamples) {
    DList({ classes("rules") }) {
        Links()
        Format()
        Versions()
        Schemas()
        Waiting(examples)
        Errors()
        Rule("Caching") {
            Text("Each answer has an ")
            Mono("ETag")
            Text(". Send it again in ")
            Mono("If-None-Match")
            Text(". If the answer did not change, the status is ")
            Mono("304 Not Modified")
            Text(".")
        }
        Rule("Changes") {
            Text(
                "The API is in development. Until its first release, version 1 can change" +
                    " without notice.",
            )
        }
    }
}

@Composable
private fun Links() {
    Rule("Links") {
        Text("Start at ")
        A("/api") { Mono("/api") }
        Text(". Each answer has links, in ")
        Mono("_links")
        Text(
            ". To make the next request, follow a link. Do not make addresses yourself, because an" +
                " address can change. The name of a link does not change. A link with ",
        )
        Mono("\"templated\" : true")
        Text(" is a template. Replace each ")
        Mono("{name}")
        Text(" in it with a value.")
    }
}

@Composable
private fun Format() {
    Rule("Format") {
        Text("The answers are HAL, ")
        Mono("application/hal+json")
        Text(". A link name from the ")
        A(IANA, { rel(ARel.External) }) {
            Text("IANA registry")
            Span({ ariaHidden() }) { Text(" ↗") }
            Span({ classes("visually-hidden") }) { Text(" (opens the IANA registry)") }
        }
        Text(" has its usual meaning, for example ")
        Mono("self")
        Text(" or ")
        Mono("up")
        Text(". A link name that starts with ")
        Mono("av:")
        Text(" is a name of this API. Its link in ")
        Mono("curies")
        Text(" leads to its description on this page.")
    }
}

@Composable
private fun Versions() {
    Rule("Versions", "versions") {
        P {
            Text(
                "The API has a version number. This is version 1. To ask for a version, give it in" +
                    " the media type: ",
            )
            Mono("Accept: application/hal+json;version=1")
            Text(
                ". A request without a version gets version 1. A request for a version that the API" +
                    " does not have gets ",
            )
            Mono("400 Bad Request")
            Text(".")
        }
        P {
            Text(
                "A version can get new members and new links. So ignore the members and links that you" +
                    " do not know. A change that can break a client makes a new version. The API then" +
                    " also keeps the earlier version until a date that it announces in the header ",
            )
            Mono("Sunset")
            Text(" of its answers.")
        }
    }
}

@Composable
private fun Schemas() {
    Rule("Schemas") {
        Text("An answer for a ")
        A("#text") { Text("text") }
        Text(", a ")
        A("#occurrence") { Text("occurrence") }
        Text(" or a ")
        A("#difference") { Text("difference") }
        Text(" links to its JSON Schema, ")
        Mono("describedby")
        Text(". The schemas of version 1 are in ")
        Mono("/api/schemas/v1/")
        Text(". A schema lets an answer have members that it does not name.")
    }
}

@Composable
private fun Waiting(examples: ApiExamples) {
    Rule("Waiting", "waiting") {
        P {
            Text(
                "The viewer makes a text the first time that someone asks for it. Until the text is" +
                    " ready, the answer is ",
            )
            Mono("202 Accepted")
            Text(". The answer has ")
            Mono("Retry-After")
            Text(", in seconds, and a link to the ")
            A("#preparation") { Text("preparation") }
            Text(".")
        }
        P {
            Text(
                "The viewer also reads an act from the Publications Office the first time that someone" +
                    " asks for it. Until it has the act, the answer is ",
            )
            Mono("202 Accepted")
            Text(". The answer has ")
            Mono("Retry-After")
            Text(", in seconds, and ")
            Mono("Location")
            Text(": the address to ask again. If no act has the identifier, the answer is ")
            Mono("404 Not Found")
            Text(".")
        }
        P {
            Text("To wait without asking again, follow the link ")
            MonoLink("#events", "av:events")
            Text(" of the preparation. It is a stream of events. The last event is ")
            Mono("settled")
            Text(":")
        }
        ApiExampleCard(examples.of("act/events"))
    }
}

@Composable
private fun Errors() {
    Rule("Errors") {
        Text("An error is a problem, ")
        Mono("application/problem+json")
        Text(
            ". Its status tells the type of error. If the status is not enough, the problem also has a ",
        )
        Mono("type")
        Text(". The types are in ")
        A("#problems") { Text("Problem types") }
        Text(".")
    }
}

/** Writes a convention of the API: its [term], with an anchor if it has an [id], and the rule. */
@Composable
private fun Rule(
    term: String,
    id: String? = null,
    content: @Composable () -> Unit,
) {
    DTerm(attrs = {
        classes("term")
        id?.let { this.id(it) }
    }) { Text(term) }
    DDescription(attrs = { classes("rule") }) { content() }
}
