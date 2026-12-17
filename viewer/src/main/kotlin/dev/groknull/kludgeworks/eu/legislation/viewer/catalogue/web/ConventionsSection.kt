// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Prose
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
        Prose(
            """
            The API gives the text of an EU act on a day that you choose, its versions, and the changes between two
            days, provision by provision. It is free and needs no key.
            """,
        )
        Prose(" It starts at ")
        A("/api") { Mono("/api") }
        Prose(".")
    }
}

@Composable
internal fun ResourcesLead() {
    P { Prose("The examples are answers that the API gave, for the act 2015/1998.") }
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
            Prose(
                """
                Each answer has an `ETag`. Send it again in `If-None-Match`. If the answer did not change, the status
                is `304 Not Modified`.
                """,
            )
        }
        Rule("Changes") {
            Prose("The API is in development. Until its first release, version 1 can change without notice.")
        }
    }
}

@Composable
private fun Links() {
    Rule("Links") {
        Prose("Start at ")
        A("/api") { Mono("/api") }
        Prose(". ")
        Prose(
            """
            Each answer has links, in `_links`. To make the next request, follow a link. Do not make addresses
            yourself, because an address can change. The name of a link does not change. A link with
            `"templated" : true` is a template. Replace each `{name}` in it with a value.
            """,
        )
    }
}

@Composable
private fun Format() {
    Rule("Format") {
        Prose("The answers are HAL, `application/hal+json`. A link name from the ")
        A(IANA, { rel(ARel.External) }) {
            Text("IANA registry")
            Span({ ariaHidden() }) { Text(" ↗") }
            Span({ classes("visually-hidden") }) { Text(" (opens the IANA registry)") }
        }
        Prose(" has its usual meaning, for example `self` or `up`. ")
        Prose(
            """
            A link name that starts with `av:` is a name of this API. Its link in `curies` leads to its description
            on this page.
            """,
        )
    }
}

@Composable
private fun Versions() {
    Rule("Versions", "versions") {
        P {
            Prose(
                """
                The API has a version number. This is version 1. To ask for a version, give it in the media type:
                `Accept: application/hal+json;version=1`. A request without a version gets version 1. A request for a
                version that the API does not have gets `400 Bad Request`.
                """,
            )
        }
        P {
            Prose(
                """
                A version can get new members and new links. So ignore the members and links that you do not know. A
                change that can break a client makes a new version. The API then also keeps the earlier version until
                a date that it announces in the header `Sunset` of its answers.
                """,
            )
        }
    }
}

@Composable
private fun Schemas() {
    Rule("Schemas") {
        Prose(
            """
            An answer for a [text](#text), a [occurrence](#occurrence) or a [difference](#difference) links to its
            JSON Schema, `describedby`. The schemas of version 1 are in `/api/schemas/v1/`. A schema lets an answer
            have members that it does not name.
            """,
        )
    }
}

@Composable
private fun Waiting(examples: ApiExamples) {
    Rule("Waiting", "waiting") {
        P {
            Prose(
                """
                The viewer makes a text the first time that someone asks for it. Until the text is ready, the answer
                is `202 Accepted`. The answer has `Retry-After`, in seconds, and a link to the
                [preparation](#preparation).
                """,
            )
        }
        P {
            Prose(
                """
                The viewer also reads an act from the Publications Office the first time that someone asks for it.
                Until it has the act, the answer is `202 Accepted`. The answer has `Retry-After`, in seconds, and
                `Location`: the address to ask again. If no act has the identifier, the answer is `404 Not Found`.
                """,
            )
        }
        P {
            Prose(
                """
                To wait without asking again, follow the link [`av:events`](#events) of the preparation. It is a
                stream of events. The last event is `settled`:
                """,
            )
        }
        ApiExampleCard(examples.of("act/events"))
    }
}

@Composable
private fun Errors() {
    Rule("Errors") {
        Prose(
            """
            An error is a problem, `application/problem+json`. Its status tells the type of error. If the status is
            not enough, the problem also has a `type`. The types are in [Problem types](#problems).
            """,
        )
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
